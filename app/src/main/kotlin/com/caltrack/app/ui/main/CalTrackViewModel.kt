package com.caltrack.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.caltrack.app.data.CalTrackRepository
import com.caltrack.app.data.DailySummary
import com.caltrack.app.data.local.FoodCacheEntity
import com.caltrack.app.data.local.MealItemEntity
import com.caltrack.app.data.local.MealWithItems
import com.caltrack.app.data.nutrition.NutritionMath
import com.caltrack.app.data.prefs.AppSettings
import com.caltrack.app.data.update.InstallLaunchResult
import com.caltrack.app.data.update.ReleaseInfo
import com.caltrack.app.data.update.UpdateCheckResult
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PeriodAverage(
  val avgCalories: Int = 0,
  val avgProteinGrams: Double = 0.0,
  val loggedDays: Int = 0,
)

sealed interface UpdateUiState {
  data object Idle : UpdateUiState

  data object Checking : UpdateUiState

  data object UpToDate : UpdateUiState

  data class Available(val release: ReleaseInfo, val bannerDismissed: Boolean = false) :
    UpdateUiState

  data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateUiState

  data class ReadyToInstall(
    val release: ReleaseInfo,
    val apkFile: File,
    val needsPermissionHint: Boolean = false,
  ) : UpdateUiState

  data class Error(val message: String) : UpdateUiState
}

data class CalTrackUiState(
  val selectedDate: LocalDate = LocalDate.now(),
  val visibleMonth: YearMonth = YearMonth.now(),
  val isCalendarExpanded: Boolean = false,
  val inputText: String = "",
  val meals: List<MealWithItems> = emptyList(),
  val dayTotalCalories: Int = 0,
  val dayTotalProteinGrams: Double = 0.0,
  val dailySummaries: Map<String, DailySummary> = emptyMap(),
  val weeklyAverage: PeriodAverage = PeriodAverage(),
  val monthlyAverage: PeriodAverage = PeriodAverage(),
  val foodCache: List<FoodCacheEntity> = emptyList(),
  val cacheSuggestions: List<FoodCacheEntity> = emptyList(),
  val settings: AppSettings = AppSettings(),
  val appVersion: String = "1.1.0",
  val updateState: UpdateUiState = UpdateUiState.Idle,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalTrackViewModel(private val repository: CalTrackRepository) : ViewModel() {

  private val selectedDate = MutableStateFlow(LocalDate.now())
  private val visibleMonth = MutableStateFlow(YearMonth.now())
  private val isCalendarExpanded = MutableStateFlow(false)
  private val inputText = MutableStateFlow("")
  private val updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)

  init {
    viewModelScope.launch {
      if (repository.shouldAutoCheckUpdatesToday()) {
        when (val result = repository.checkForUpdates()) {
          is UpdateCheckResult.UpdateAvailable -> {
            updateState.value = UpdateUiState.Available(result.release)
          }
          else -> {
            // Stay silent on auto-check when up to date or offline
          }
        }
      }
    }
  }

  private val mealsForSelectedDate =
    selectedDate.flatMapLatest { date -> repository.observeMealsForDate(date) }

  private val monthSummaries =
    visibleMonth.flatMapLatest { month -> repository.observeDailySummariesForMonth(month) }

  private val weekWindowSummaries =
    selectedDate.flatMapLatest { date ->
      repository.observeDailySummariesInRange(date.minusDays(6), date)
    }

  private val headerState =
    combine(selectedDate, visibleMonth, isCalendarExpanded, inputText) {
      date,
      month,
      expanded,
      input ->
      HeaderSlice(date, month, expanded, input)
    }

  private val dataState =
    combine(
      mealsForSelectedDate,
      monthSummaries,
      weekWindowSummaries,
      repository.observeFoodCache(),
      repository.settingsFlow,
    ) { meals, monthMap, weekMap, cache, settings ->
      DataSlice(meals, monthMap, weekMap, cache, settings)
    }

  val uiState: StateFlow<CalTrackUiState> =
    combine(headerState, dataState, updateState) { header, data, update ->
        val dayCalories = data.meals.sumOf { it.totalCalories }
        val dayProtein = NutritionMath.roundOneDecimal(data.meals.sumOf { it.totalProteinGrams })

        val monthPrefix = header.visibleMonth.toString() // YYYY-MM
        val loggedMonthDays =
          data.monthSummaries.values.filter {
            it.dateIso.startsWith(monthPrefix) && (it.totalCalories > 0 || it.totalProteinGrams > 0.0)
          }
        val monthlyAvg = computeAverage(loggedMonthDays)

        val loggedWeekDays =
          data.weekSummaries.values.filter { it.totalCalories > 0 || it.totalProteinGrams > 0.0 }
        val weeklyAvg = computeAverage(loggedWeekDays)

        val suggestions = computeSuggestions(header.inputText, data.foodCache)

        CalTrackUiState(
          selectedDate = header.selectedDate,
          visibleMonth = header.visibleMonth,
          isCalendarExpanded = header.isCalendarExpanded,
          inputText = header.inputText,
          meals = data.meals,
          dayTotalCalories = dayCalories,
          dayTotalProteinGrams = dayProtein,
          dailySummaries = data.monthSummaries,
          weeklyAverage = weeklyAvg,
          monthlyAverage = monthlyAvg,
          foodCache = data.foodCache,
          cacheSuggestions = suggestions,
          settings = data.settings,
          appVersion = repository.currentAppVersion(),
          updateState = update,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalTrackUiState(),
      )

  private fun computeAverage(days: List<DailySummary>): PeriodAverage {
    if (days.isEmpty()) return PeriodAverage()
    val avgKcal = (days.sumOf { it.totalCalories }.toDouble() / days.size).roundToInt()
    val avgProtein = NutritionMath.roundOneDecimal(days.sumOf { it.totalProteinGrams } / days.size)
    return PeriodAverage(avgCalories = avgKcal, avgProteinGrams = avgProtein, loggedDays = days.size)
  }

  private fun computeSuggestions(
    rawInput: String,
    cache: List<FoodCacheEntity>,
  ): List<FoodCacheEntity> {
    if (cache.isEmpty()) return emptyList()
    val activeSegment = rawInput.substringAfterLast(',').substringAfterLast('\n').trim()
    if (activeSegment.isBlank()) {
      return emptyList()
    }
    val query =
      activeSegment
        .replace(Regex("^\\d+(?:\\.\\d+)?\\s*(kg|kgs|g|gm|gms|gram|grams|ml|mls)?\\s*", RegexOption.IGNORE_CASE), "")
        .trim()
        .lowercase()
    if (query.length < 2) return emptyList()

    return cache
      .filter {
        it.displayName.lowercase().contains(query) || it.canonicalKey.contains(query)
      }
      .take(5)
  }

  fun selectDate(date: LocalDate) {
    val today = LocalDate.now()
    val clamped = if (date.isAfter(today)) today else date
    selectedDate.value = clamped
    visibleMonth.value = YearMonth.from(clamped)
  }

  fun shiftWeek(deltaWeeks: Long) {
    val today = LocalDate.now()
    val next = selectedDate.value.plusWeeks(deltaWeeks)
    selectDate(if (next.isAfter(today)) today else next)
  }

  fun shiftMonth(deltaMonths: Long) {
    val currentMonth = YearMonth.now()
    val next = visibleMonth.value.plusMonths(deltaMonths)
    visibleMonth.value = if (next.isAfter(currentMonth)) currentMonth else next
  }

  fun jumpToToday() {
    selectDate(LocalDate.now())
  }

  fun toggleCalendarExpanded() {
    isCalendarExpanded.value = !isCalendarExpanded.value
  }

  fun updateInputText(text: String) {
    inputText.value = text
  }

  fun applyCacheSuggestion(food: FoodCacheEntity) {
    val current = inputText.value
    val lastCommaIdx = current.lastIndexOf(',')
    val prefix = if (lastCommaIdx >= 0) current.substring(0, lastCommaIdx + 1) + " " else ""
    val activeSegment =
      if (lastCommaIdx >= 0) current.substring(lastCommaIdx + 1).trim() else current.trim()

    val weightMatch =
      Regex("^(\\d+(?:\\.\\d+)?\\s*(?:kg|kgs|g|gm|gms|gram|grams|ml|mls))\\b", RegexOption.IGNORE_CASE)
        .find(activeSegment)

    val prepPrefix = if (food.prepState == "raw") "raw " else ""
    val inserted =
      if (weightMatch != null) {
        "${weightMatch.groupValues[1]} $prepPrefix${food.displayName}"
      } else {
        "100g $prepPrefix${food.displayName}"
      }
    inputText.value = "$prefix$inserted, "
  }

  fun submitMeal() {
    val text = inputText.value.trim()
    if (text.isEmpty()) return
    val date = selectedDate.value
    inputText.value = ""
    viewModelScope.launch { repository.submitMeal(date, text) }
  }

  fun retryMeal(mealId: Long) {
    repository.retryMeal(mealId)
  }

  fun deleteMeal(mealId: Long) {
    viewModelScope.launch { repository.deleteMeal(mealId) }
  }

  fun relogMealToSelectedDate(meal: MealWithItems) {
    val target = selectedDate.value
    viewModelScope.launch { repository.copyMealToDate(meal, target) }
  }

  fun relogMealToday(meal: MealWithItems) {
    viewModelScope.launch { repository.copyMealToDate(meal, LocalDate.now()) }
  }

  fun updateMealItem(item: MealItemEntity, updateFoodCache: Boolean) {
    viewModelScope.launch { repository.updateMealItem(item, updateFoodCache) }
  }

  fun deleteMealItem(item: MealItemEntity) {
    viewModelScope.launch { repository.deleteMealItem(item.id, item.mealId) }
  }

  fun addManualMeal(
    foodName: String,
    weightGrams: Double,
    kcalPer100g: Double,
    proteinPer100g: Double,
    prepState: String,
    saveToCache: Boolean,
  ) {
    val date = selectedDate.value
    viewModelScope.launch {
      repository.addManualMeal(
        date = date,
        foodName = foodName,
        weightGrams = weightGrams,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        prepState = prepState,
        saveToCache = saveToCache,
      )
    }
  }

  fun resolveFailedMealManually(
    mealId: Long,
    foodName: String,
    weightGrams: Double,
    kcalPer100g: Double,
    proteinPer100g: Double,
    prepState: String,
    saveToCache: Boolean,
  ) {
    viewModelScope.launch {
      repository.resolveFailedMealManually(
        mealId = mealId,
        foodName = foodName,
        weightGrams = weightGrams,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        prepState = prepState,
        saveToCache = saveToCache,
      )
    }
  }

  fun saveApiKey(apiKey: String) {
    viewModelScope.launch { repository.saveApiKey(apiKey) }
  }

  fun saveModelId(modelId: String) {
    viewModelScope.launch { repository.saveModelId(modelId) }
  }

  fun resetDailyApiCounter() {
    viewModelScope.launch { repository.resetDailyApiCounter() }
  }

  fun upsertFoodCache(
    displayName: String,
    prepState: String,
    kcalPer100g: Double,
    proteinPer100g: Double,
    assumptionNote: String,
  ) {
    viewModelScope.launch {
      repository.upsertVerifiedFoodCache(
        displayName = displayName,
        prepState = prepState,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        assumptionNote = assumptionNote,
      )
    }
  }

  fun deleteFoodCache(canonicalKey: String) {
    viewModelScope.launch { repository.deleteFoodCache(canonicalKey) }
  }

  fun checkForUpdatesManually() {
    if (updateState.value is UpdateUiState.Checking || updateState.value is UpdateUiState.Downloading) {
      return
    }
    updateState.value = UpdateUiState.Checking
    viewModelScope.launch {
      updateState.value =
        when (val result = repository.checkForUpdates()) {
          is UpdateCheckResult.UpdateAvailable -> UpdateUiState.Available(result.release)
          UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate
          is UpdateCheckResult.Error -> UpdateUiState.Error(result.message)
        }
    }
  }

  fun downloadAndInstallUpdate() {
    val release =
      when (val current = updateState.value) {
        is UpdateUiState.Available -> current.release
        is UpdateUiState.ReadyToInstall -> {
          installDownloadedApk(current.release, current.apkFile)
          return
        }
        else -> return
      }

    updateState.value = UpdateUiState.Downloading(release, 0f)
    viewModelScope.launch {
      val downloadResult =
        repository.downloadUpdateApk(release) { progress ->
          updateState.value = UpdateUiState.Downloading(release, progress)
        }
      downloadResult.fold(
        onSuccess = { apkFile -> installDownloadedApk(release, apkFile) },
        onFailure = { error ->
          updateState.value = UpdateUiState.Error(error.message ?: "Download failed.")
        },
      )
    }
  }

  private fun installDownloadedApk(release: ReleaseInfo, apkFile: File) {
    val launchResult = repository.launchUpdateInstaller(apkFile)
    updateState.value =
      UpdateUiState.ReadyToInstall(
        release = release,
        apkFile = apkFile,
        needsPermissionHint = launchResult == InstallLaunchResult.NEEDS_INSTALL_PERMISSION,
      )
  }

  fun dismissUpdateBanner() {
    val current = updateState.value
    if (current is UpdateUiState.Available) {
      updateState.value = current.copy(bannerDismissed = true)
    }
  }

  private data class HeaderSlice(
    val selectedDate: LocalDate,
    val visibleMonth: YearMonth,
    val isCalendarExpanded: Boolean,
    val inputText: String,
  )

  private data class DataSlice(
    val meals: List<MealWithItems>,
    val monthSummaries: Map<String, DailySummary>,
    val weekSummaries: Map<String, DailySummary>,
    val foodCache: List<FoodCacheEntity>,
    val settings: AppSettings,
  )

  companion object {
    fun factory(repository: CalTrackRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return CalTrackViewModel(repository) as T
        }
      }
  }
}
