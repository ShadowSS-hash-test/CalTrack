package com.caltrack.app.data

import com.caltrack.app.BuildConfig
import com.caltrack.app.data.local.CalTrackDao
import com.caltrack.app.data.local.FoodCacheEntity
import com.caltrack.app.data.local.ItemSource
import com.caltrack.app.data.local.MealEntryEntity
import com.caltrack.app.data.local.MealItemEntity
import com.caltrack.app.data.local.MealStatus
import com.caltrack.app.data.local.MealWithItems
import com.caltrack.app.data.nutrition.GeminiClient
import com.caltrack.app.data.nutrition.GeminiResult
import com.caltrack.app.data.nutrition.LocalMealParser
import com.caltrack.app.data.nutrition.NutritionMath
import com.caltrack.app.data.prefs.AppSettings
import com.caltrack.app.data.prefs.SettingsStore
import com.caltrack.app.data.update.AppUpdater
import com.caltrack.app.data.update.InstallLaunchResult
import com.caltrack.app.data.update.ReleaseInfo
import com.caltrack.app.data.update.UpdateCheckResult
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class DailySummary(
  val dateIso: String,
  val totalCalories: Int,
  val totalProteinGrams: Double,
  val mealCount: Int,
)

class CalTrackRepository(
  private val dao: CalTrackDao,
  private val settingsStore: SettingsStore,
  private val geminiClient: GeminiClient,
  private val appUpdater: AppUpdater,
) {
  private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

  fun observeMealsForDate(date: LocalDate): Flow<List<MealWithItems>> =
    dao.observeMealsForDate(date.toString())

  fun observeDailySummariesInRange(
    startDate: LocalDate,
    endDate: LocalDate,
  ): Flow<Map<String, DailySummary>> {
    return dao.observeMealsInRange(startDate.toString(), endDate.toString()).map { meals ->
      meals
        .groupBy { it.meal.dateIso }
        .mapValues { (dateIso, dayMeals) ->
          DailySummary(
            dateIso = dateIso,
            totalCalories = dayMeals.sumOf { it.totalCalories },
            totalProteinGrams = NutritionMath.roundOneDecimal(dayMeals.sumOf { it.totalProteinGrams }),
            mealCount = dayMeals.size,
          )
        }
    }
  }

  fun observeDailySummariesForMonth(month: YearMonth): Flow<Map<String, DailySummary>> {
    val start = month.atDay(1).minusDays(7)
    val end = month.atEndOfMonth().plusDays(7)
    return observeDailySummariesInRange(start, end)
  }

  fun observeFoodCache(): Flow<List<FoodCacheEntity>> = dao.observeAllFoodCache()

  /**
   * Optimistically saves the meal as PENDING immediately, then resolves via local FoodCache
   * and (only for cache misses) a single batched Gemini API call.
   */
  suspend fun submitMeal(date: LocalDate, rawInput: String): Long {
    val cleaned = rawInput.trim()
    require(cleaned.isNotEmpty()) { "Meal text cannot be empty" }

    val mealId =
      dao.insertMeal(
        MealEntryEntity(
          dateIso = date.toString(),
          createdAtEpochMs = System.currentTimeMillis(),
          rawInput = cleaned,
          status = MealStatus.PENDING,
          errorMessage = null,
          usedApi = false,
        )
      )

    backgroundScope.launch { resolveMealInternal(mealId, cleaned) }
    return mealId
  }

  fun retryMeal(mealId: Long) {
    backgroundScope.launch {
      val existing = dao.getMealWithItems(mealId) ?: return@launch
      dao.updateMealStatus(mealId, MealStatus.PENDING, null, existing.meal.usedApi)
      resolveMealInternal(mealId, existing.meal.rawInput)
    }
  }

  private suspend fun resolveMealInternal(mealId: Long, rawInput: String) {
    val nowMs = System.currentTimeMillis()
    val cache = dao.getAllFoodCacheOnce()
    val split = LocalMealParser.resolveAgainstCache(rawInput, cache)

    val resolvedItems = mutableListOf<MealItemEntity>()
    for (hit in split.cacheHits) {
      dao.incrementFoodUseCount(hit.food.canonicalKey, nowMs)
      resolvedItems.add(
        MealItemEntity(
          mealId = mealId,
          name = hit.food.displayName,
          canonicalKey = hit.food.canonicalKey,
          weightGrams = hit.weightGrams,
          kcalPer100g = hit.food.kcalPer100g,
          proteinPer100g = hit.food.proteinPer100g,
          prepState = hit.food.prepState,
          assumptionNote = hit.food.defaultAssumption,
          confidence = if (hit.food.isUserVerified) "verified" else "cached",
          source = ItemSource.CACHE,
        )
      )
    }

    // 0 API calls fast-path!
    if (split.isFullCacheHit) {
      dao.replaceMealItemsAndStatus(
        mealId = mealId,
        items = resolvedItems,
        status = MealStatus.RESOLVED,
        errorMessage = null,
        usedApi = false,
      )
      return
    }

    val uncachedText = split.uncachedPromptText ?: rawInput
    val settings = settingsStore.getCurrentSettings()
    if (!settings.hasApiKey) {
      dao.replaceMealItemsAndStatus(
        mealId = mealId,
        items = resolvedItems,
        status = MealStatus.FAILED,
        errorMessage = "Add your Gemini API key in Settings, or tap Manual to enter macros.",
        usedApi = false,
      )
      return
    }

    val result = geminiClient.estimateMeal(uncachedText, settings.apiKey, settings.modelId)
    // Track API call on any attempt that reached the Gemini server
    if (result !is GeminiResult.NetworkError && result !is GeminiResult.InvalidApiKey) {
      settingsStore.incrementDailyApiCalls()
    }

    when (result) {
      is GeminiResult.Success -> {
        for (item in result.items) {
          val prep = NutritionMath.normalizePrepState(item.prepState)
          val key =
            if (item.canonicalKey.contains("|")) {
              val parts = item.canonicalKey.split("|", limit = 2)
              NutritionMath.buildCanonicalKey(parts[0], parts[1])
            } else {
              NutritionMath.buildCanonicalKey(item.name, prep)
            }

          // Respect user-verified label entries if Gemini parsed the same canonical food!
          val verifiedExisting = dao.getFoodCacheByKey(key)?.takeIf { it.isUserVerified }
          val kcal100 = verifiedExisting?.kcalPer100g ?: item.kcalPer100g
          val protein100 = verifiedExisting?.proteinPer100g ?: item.proteinPer100g
          val note =
            verifiedExisting?.defaultAssumption?.takeIf { it.isNotBlank() } ?: item.assumptionNote

          resolvedItems.add(
            MealItemEntity(
              mealId = mealId,
              name = verifiedExisting?.displayName ?: item.name.trim(),
              canonicalKey = key,
              weightGrams = item.weightGrams,
              kcalPer100g = kcal100,
              proteinPer100g = protein100,
              prepState = prep,
              assumptionNote = note,
              confidence = if (verifiedExisting != null) "verified" else item.confidence,
              source = if (verifiedExisting != null) ItemSource.CACHE else ItemSource.GEMINI,
            )
          )

          if (verifiedExisting != null) {
            dao.incrementFoodUseCount(key, nowMs)
          } else {
            val existingAny = dao.getFoodCacheByKey(key)
            dao.upsertFoodCache(
              FoodCacheEntity(
                canonicalKey = key,
                displayName = item.name.trim(),
                prepState = prep,
                kcalPer100g = item.kcalPer100g,
                proteinPer100g = item.proteinPer100g,
                defaultAssumption = item.assumptionNote.ifBlank { prep },
                isUserVerified = false,
                useCount = (existingAny?.useCount ?: 0) + 1,
                updatedAtEpochMs = nowMs,
              )
            )
          }
        }

        dao.replaceMealItemsAndStatus(
          mealId = mealId,
          items = resolvedItems,
          status = MealStatus.RESOLVED,
          errorMessage = null,
          usedApi = true,
        )
      }
      is GeminiResult.QuotaExceeded ->
        saveFailure(mealId, resolvedItems, result.message, usedApi = true)
      is GeminiResult.InvalidApiKey ->
        saveFailure(mealId, resolvedItems, result.message, usedApi = false)
      is GeminiResult.ModelNotFound ->
        saveFailure(mealId, resolvedItems, result.message, usedApi = true)
      is GeminiResult.NetworkError ->
        saveFailure(mealId, resolvedItems, result.message, usedApi = false)
      is GeminiResult.ParseError ->
        saveFailure(mealId, resolvedItems, result.message, usedApi = true)
      is GeminiResult.ApiError ->
        saveFailure(mealId, resolvedItems, result.message, usedApi = true)
    }
  }

  private suspend fun saveFailure(
    mealId: Long,
    partialCacheItems: List<MealItemEntity>,
    errorMessage: String,
    usedApi: Boolean,
  ) {
    dao.replaceMealItemsAndStatus(
      mealId = mealId,
      items = partialCacheItems,
      status = MealStatus.FAILED,
      errorMessage = errorMessage,
      usedApi = usedApi,
    )
  }

  suspend fun addManualMeal(
    date: LocalDate,
    foodName: String,
    weightGrams: Double,
    kcalPer100g: Double,
    proteinPer100g: Double,
    prepState: String,
    saveToCache: Boolean = true,
  ) {
    val cleanName = foodName.trim()
    val cleanPrep = NutritionMath.normalizePrepState(prepState)
    val key = NutritionMath.buildCanonicalKey(cleanName, cleanPrep)
    val rawLabel = "${NutritionMath.formatWeight(weightGrams)} $cleanName"

    val mealId =
      dao.insertMeal(
        MealEntryEntity(
          dateIso = date.toString(),
          createdAtEpochMs = System.currentTimeMillis(),
          rawInput = rawLabel,
          status = MealStatus.MANUAL,
          errorMessage = null,
          usedApi = false,
        )
      )

    dao.insertItem(
      MealItemEntity(
        mealId = mealId,
        name = cleanName,
        canonicalKey = key,
        weightGrams = weightGrams,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        prepState = cleanPrep,
        assumptionNote = "manual · $cleanPrep",
        confidence = "verified",
        source = ItemSource.MANUAL,
      )
    )

    if (saveToCache) {
      upsertVerifiedFoodCache(cleanName, cleanPrep, kcalPer100g, proteinPer100g, "verified · $cleanPrep")
    }
  }

  suspend fun resolveFailedMealManually(
    mealId: Long,
    foodName: String,
    weightGrams: Double,
    kcalPer100g: Double,
    proteinPer100g: Double,
    prepState: String,
    saveToCache: Boolean = true,
  ) {
    val cleanName = foodName.trim()
    val cleanPrep = NutritionMath.normalizePrepState(prepState)
    val key = NutritionMath.buildCanonicalKey(cleanName, cleanPrep)

    val item =
      MealItemEntity(
        mealId = mealId,
        name = cleanName,
        canonicalKey = key,
        weightGrams = weightGrams,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        prepState = cleanPrep,
        assumptionNote = "manual · $cleanPrep",
        confidence = "verified",
        source = ItemSource.MANUAL,
      )

    dao.replaceMealItemsAndStatus(
      mealId = mealId,
      items = listOf(item),
      status = MealStatus.MANUAL,
      errorMessage = null,
      usedApi = false,
    )

    if (saveToCache) {
      upsertVerifiedFoodCache(cleanName, cleanPrep, kcalPer100g, proteinPer100g, "verified · $cleanPrep")
    }
  }

  suspend fun updateMealItem(item: MealItemEntity, updateFoodCache: Boolean = true) {
    val cleanPrep = NutritionMath.normalizePrepState(item.prepState)
    val cleanKey = NutritionMath.buildCanonicalKey(item.name, cleanPrep)
    val updated =
      item.copy(
        name = item.name.trim(),
        canonicalKey = cleanKey,
        prepState = cleanPrep,
        source = ItemSource.USER_EDITED,
        confidence = "verified",
      )
    dao.updateItem(updated)

    if (updateFoodCache) {
      upsertVerifiedFoodCache(
        displayName = updated.name,
        prepState = cleanPrep,
        kcalPer100g = updated.kcalPer100g,
        proteinPer100g = updated.proteinPer100g,
        assumptionNote = updated.assumptionNote.ifBlank { cleanPrep },
      )
    }
  }

  suspend fun deleteMealItem(itemId: Long, mealId: Long) {
    dao.deleteItemById(itemId)
    val remaining = dao.getMealWithItems(mealId)
    if (remaining != null && remaining.items.isEmpty()) {
      dao.deleteMealById(mealId)
    }
  }

  suspend fun deleteMeal(mealId: Long) {
    dao.deleteMealById(mealId)
  }

  /** Instant 0-API repeat log of an existing meal onto the target date. */
  suspend fun copyMealToDate(sourceMeal: MealWithItems, targetDate: LocalDate) {
    val nowMs = System.currentTimeMillis()
    val newMealId =
      dao.insertMeal(
        MealEntryEntity(
          dateIso = targetDate.toString(),
          createdAtEpochMs = nowMs,
          rawInput = sourceMeal.meal.rawInput,
          status = MealStatus.RESOLVED,
          errorMessage = null,
          usedApi = false,
        )
      )
    val copiedItems =
      sourceMeal.items.map {
        it.copy(id = 0, mealId = newMealId, source = ItemSource.CACHE)
      }
    if (copiedItems.isNotEmpty()) {
      dao.insertItems(copiedItems)
    }
  }

  suspend fun upsertVerifiedFoodCache(
    displayName: String,
    prepState: String,
    kcalPer100g: Double,
    proteinPer100g: Double,
    assumptionNote: String,
  ) {
    val cleanName = displayName.trim()
    val cleanPrep = NutritionMath.normalizePrepState(prepState)
    val key = NutritionMath.buildCanonicalKey(cleanName, cleanPrep)
    val existing = dao.getFoodCacheByKey(key)
    dao.upsertFoodCache(
      FoodCacheEntity(
        canonicalKey = key,
        displayName = cleanName,
        prepState = cleanPrep,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        defaultAssumption = assumptionNote.ifBlank { cleanPrep },
        isUserVerified = true,
        useCount = (existing?.useCount ?: 0) + 1,
        updatedAtEpochMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun deleteFoodCache(canonicalKey: String) {
    dao.deleteFoodCacheByKey(canonicalKey)
  }

  suspend fun saveApiKey(apiKey: String) = settingsStore.saveApiKey(apiKey)

  suspend fun saveModelId(modelId: String) = settingsStore.saveModelId(modelId)

  suspend fun resetDailyApiCounter() = settingsStore.resetDailyApiCalls()

  // --- App Updates ---

  fun currentAppVersion(): String = BuildConfig.VERSION_NAME

  suspend fun shouldAutoCheckUpdatesToday(): Boolean = settingsStore.shouldAutoCheckUpdatesToday()

  suspend fun checkForUpdates(): UpdateCheckResult {
    val result = appUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
    if (result !is UpdateCheckResult.Error) {
      settingsStore.markUpdateCheckedToday()
    }
    return result
  }

  suspend fun downloadUpdateApk(
    release: ReleaseInfo,
    onProgress: (Float) -> Unit,
  ): Result<File> = appUpdater.downloadApk(release, onProgress)

  fun launchUpdateInstaller(apkFile: File): InstallLaunchResult =
    appUpdater.launchApkInstaller(apkFile)
}
