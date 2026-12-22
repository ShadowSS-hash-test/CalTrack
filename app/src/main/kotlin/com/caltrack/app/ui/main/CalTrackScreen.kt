package com.caltrack.app.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.caltrack.app.data.local.FoodCacheEntity
import com.caltrack.app.data.local.ItemSource
import com.caltrack.app.data.local.MealEntryEntity
import com.caltrack.app.data.local.MealItemEntity
import com.caltrack.app.data.local.MealStatus
import com.caltrack.app.data.local.MealWithItems
import com.caltrack.app.data.nutrition.NutritionMath
import com.caltrack.app.ui.components.CalendarHeaderSection
import com.caltrack.app.ui.components.CalTrackLogoMark
import com.caltrack.app.ui.components.EditItemSheet
import com.caltrack.app.ui.components.ManualEntrySheet
import com.caltrack.app.ui.components.MealCard
import com.caltrack.app.ui.components.SettingsSheet
import com.caltrack.app.ui.theme.CalTrackTheme
import com.caltrack.app.ui.theme.LocalMacroColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val DAY_HEADER_FMT = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

@Composable
fun CalTrackScreen(viewModel: CalTrackViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  var showSettings by remember { mutableStateOf(false) }
  var showManualAdd by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<MealItemEntity?>(null) }
  var resolvingFailedMeal by remember { mutableStateOf<MealWithItems?>(null) }

  CalTrackScreenContent(
    state = state,
    onSelectDate = viewModel::selectDate,
    onShiftWeek = viewModel::shiftWeek,
    onShiftMonth = viewModel::shiftMonth,
    onToggleCalendarExpanded = viewModel::toggleCalendarExpanded,
    onJumpToday = viewModel::jumpToToday,
    onOpenSettings = { showSettings = true },
    onOpenManualAdd = { showManualAdd = true },
    onInputTextChange = viewModel::updateInputText,
    onApplyCacheSuggestion = viewModel::applyCacheSuggestion,
    onSubmitMeal = viewModel::submitMeal,
    onItemClick = { editingItem = it },
    onRetryMeal = viewModel::retryMeal,
    onResolveFailedManually = { resolvingFailedMeal = it },
    onRepeatMeal = viewModel::relogMealToSelectedDate,
    onDeleteMeal = viewModel::deleteMeal,
    onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
    onDismissUpdateBanner = viewModel::dismissUpdateBanner,
  )

  editingItem?.let { item ->
    EditItemSheet(
      item = item,
      onDismiss = { editingItem = null },
      onSave = { updated, saveToCache -> viewModel.updateMealItem(updated, saveToCache) },
      onDelete = { viewModel.deleteMealItem(it) },
    )
  }

  if (showManualAdd) {
    ManualEntrySheet(
      onDismiss = { showManualAdd = false },
      onConfirm = { name, weight, kcal100, protein100, prep, saveToCache ->
        viewModel.addManualMeal(name, weight, kcal100, protein100, prep, saveToCache)
      },
    )
  }

  resolvingFailedMeal?.let { failed ->
    ManualEntrySheet(
      initialName = failed.meal.rawInput,
      title = "Enter Macros Manually",
      onDismiss = { resolvingFailedMeal = null },
      onConfirm = { name, weight, kcal100, protein100, prep, saveToCache ->
        viewModel.resolveFailedMealManually(
          mealId = failed.meal.id,
          foodName = name,
          weightGrams = weight,
          kcalPer100g = kcal100,
          proteinPer100g = protein100,
          prepState = prep,
          saveToCache = saveToCache,
        )
      },
    )
  }

  if (showSettings) {
    SettingsSheet(
      settings = state.settings,
      foodCache = state.foodCache,
      appVersion = state.appVersion,
      updateState = state.updateState,
      onDismiss = { showSettings = false },
      onSaveApiKey = viewModel::saveApiKey,
      onSaveModelId = viewModel::saveModelId,
      onResetQuota = viewModel::resetDailyApiCounter,
      onDeleteCachedFood = viewModel::deleteFoodCache,
      onCheckForUpdates = viewModel::checkForUpdatesManually,
      onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
    )
  }
}

@Composable
fun CalTrackScreenContent(
  state: CalTrackUiState,
  onSelectDate: (LocalDate) -> Unit,
  onShiftWeek: (Long) -> Unit,
  onShiftMonth: (Long) -> Unit,
  onToggleCalendarExpanded: () -> Unit,
  onJumpToday: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenManualAdd: () -> Unit,
  onInputTextChange: (String) -> Unit,
  onApplyCacheSuggestion: (FoodCacheEntity) -> Unit,
  onSubmitMeal: () -> Unit,
  onItemClick: (MealItemEntity) -> Unit,
  onRetryMeal: (Long) -> Unit,
  onResolveFailedManually: (MealWithItems) -> Unit,
  onRepeatMeal: (MealWithItems) -> Unit,
  onDeleteMeal: (Long) -> Unit,
  onDownloadAndInstallUpdate: () -> Unit,
  onDismissUpdateBanner: () -> Unit,
) {
  val today = LocalDate.now()
  val dateLabel =
    when (state.selectedDate) {
      today -> "Today · ${state.selectedDate.format(DAY_HEADER_FMT)}"
      today.minusDays(1) -> "Yesterday · ${state.selectedDate.format(DAY_HEADER_FMT)}"
      else -> state.selectedDate.format(DAY_HEADER_FMT)
    }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      CalendarHeaderSection(
        selectedDate = state.selectedDate,
        visibleMonth = state.visibleMonth,
        isExpanded = state.isCalendarExpanded,
        dailySummaries = state.dailySummaries,
        weeklyAverage = state.weeklyAverage,
        monthlyAverage = state.monthlyAverage,
        apiCallsUsed = state.settings.dailyApiCallsUsed,
        apiQuotaLimit = state.settings.dailyQuotaLimit,
        onSelectDate = onSelectDate,
        onShiftWeek = onShiftWeek,
        onShiftMonth = onShiftMonth,
        onToggleExpand = onToggleCalendarExpanded,
        onJumpToday = onJumpToday,
        onOpenSettings = onOpenSettings,
        modifier = Modifier.statusBarsPadding(),
      )
    },
    bottomBar = {
      QuickLogBottomBar(
        inputText = state.inputText,
        suggestions = state.cacheSuggestions,
        onInputTextChange = onInputTextChange,
        onApplySuggestion = onApplyCacheSuggestion,
        onOpenManualAdd = onOpenManualAdd,
        onSubmit = onSubmitMeal,
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Selected Day Totals Summary
      item(key = "day_totals") {
        DayTotalsCard(
          dateLabel = dateLabel,
          totalCalories = state.dayTotalCalories,
          totalProteinGrams = state.dayTotalProteinGrams,
          mealCount = state.meals.size,
        )
      }

      // Subtle update banner when a newer version is available or downloading
      val updateState = state.updateState
      val showUpdateBanner =
        (updateState is UpdateUiState.Available && !updateState.bannerDismissed) ||
          updateState is UpdateUiState.Downloading ||
          updateState is UpdateUiState.ReadyToInstall
      if (showUpdateBanner) {
        item(key = "update_banner") {
          UpdateAvailableBanner(
            updateState = updateState,
            onAction = onDownloadAndInstallUpdate,
            onDismiss = onDismissUpdateBanner,
          )
        }
      }

      // Helpful API Key Setup Banner when no key is set yet
      if (!state.settings.hasApiKey) {
        item(key = "api_key_banner") {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  Icons.Rounded.Key,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "Add your Gemini API key to auto-calculate meals, or tap + for manual logging.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              TextButton(onClick = onOpenSettings) {
                Text("Setup", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      // Empty state vs Chronological meal cards
      if (state.meals.isEmpty()) {
        item(key = "empty_state") {
          EmptyDayPlaceholder(modifier = Modifier.fillMaxWidth().padding(top = 36.dp))
        }
      } else {
        items(items = state.meals, key = { it.meal.id }) { mealWithItems ->
          MealCard(
            mealWithItems = mealWithItems,
            onItemClick = onItemClick,
            onRetry = { onRetryMeal(mealWithItems.meal.id) },
            onResolveManually = { onResolveFailedManually(mealWithItems) },
            onRepeatMeal = { onRepeatMeal(mealWithItems) },
            onDeleteMeal = { onDeleteMeal(mealWithItems.meal.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun UpdateAvailableBanner(
  updateState: UpdateUiState,
  onAction: () -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Rounded.SystemUpdateAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          val text =
            when (updateState) {
              is UpdateUiState.Available -> "Update available (v${updateState.release.versionName})"
              is UpdateUiState.Downloading ->
                "Downloading v${updateState.release.versionName}... ${(updateState.progress * 100f).roundToInt()}%"
              is UpdateUiState.ReadyToInstall ->
                if (updateState.needsPermissionHint) "Allow installs in Settings, then tap Install"
                else "Update ready (v${updateState.release.versionName})"
              else -> ""
            }
          Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }

        when (updateState) {
          is UpdateUiState.Available -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
              TextButton(onClick = onAction) {
                Text("Update", fontWeight = FontWeight.SemiBold)
              }
              IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                  Icons.Rounded.Close,
                  contentDescription = "Dismiss update banner",
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
          is UpdateUiState.ReadyToInstall -> {
            TextButton(onClick = onAction) {
              Text("Install", fontWeight = FontWeight.SemiBold)
            }
          }
          else -> Unit
        }
      }

      if (updateState is UpdateUiState.Downloading) {
        LinearProgressIndicator(
          progress = { updateState.progress },
          modifier = Modifier.fillMaxWidth().height(5.dp),
        )
      }
    }
  }
}

@Composable
private fun DayTotalsCard(
  dateLabel: String,
  totalCalories: Int,
  totalProteinGrams: Double,
  mealCount: Int,
) {
  val macroColors = LocalMacroColors.current

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = dateLabel,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = if (mealCount == 1) "1 meal" else "$mealCount meals",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Calories Card
      Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(18.dp),
        color = macroColors.calorieContainer,
        border = BorderStroke(1.dp, macroColors.calorieBorder),
      ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.LocalFireDepartment,
              contentDescription = null,
              tint = macroColors.calorie,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "CALORIES",
              style = MaterialTheme.typography.labelSmall,
              color = macroColors.calorie,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
              text = totalCalories.toString(),
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "kcal",
              style = MaterialTheme.typography.labelMedium,
              color = macroColors.calorie,
              modifier = Modifier.padding(bottom = 4.dp),
            )
          }
        }
      }

      // Protein Card
      Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(18.dp),
        color = macroColors.proteinContainer,
        border = BorderStroke(1.dp, macroColors.proteinBorder),
      ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Bolt,
              contentDescription = null,
              tint = macroColors.protein,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "PROTEIN",
              style = MaterialTheme.typography.labelSmall,
              color = macroColors.protein,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
              text = NutritionMath.formatProtein(totalProteinGrams).removeSuffix("g"),
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "grams",
              style = MaterialTheme.typography.labelMedium,
              color = macroColors.protein,
              modifier = Modifier.padding(bottom = 4.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyDayPlaceholder(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.padding(horizontal = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    CalTrackLogoMark(size = 64.dp)
    Text(
      text = "No meals logged yet",
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = "Type a meal below like \"200g chicken breast, 150g rice, 1 bowl dal\" — cooked weight is assumed unless you write raw.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun QuickLogBottomBar(
  inputText: String,
  suggestions: List<FoodCacheEntity>,
  onInputTextChange: (String) -> Unit,
  onApplySuggestion: (FoodCacheEntity) -> Unit,
  onOpenManualAdd: () -> Unit,
  onSubmit: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
      // Quick food suggestion chips
      AnimatedVisibility(visible = suggestions.isNotEmpty()) {
        LazyRow(
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(suggestions, key = { it.canonicalKey }) { food ->
            Surface(
              onClick = { onApplySuggestion(food) },
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Text(
                text = food.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          onClick = onOpenManualAdd,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(46.dp),
        ) {
          androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Manual macro entry",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        OutlinedTextField(
          value = inputText,
          onValueChange = onInputTextChange,
          placeholder = {
            Text(
              text = "e.g. 200g chicken breast, 150g rice",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
          },
          maxLines = 3,
          shape = RoundedCornerShape(20.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
              focusedTextColor = MaterialTheme.colorScheme.onSurface,
              unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { if (inputText.isNotBlank()) onSubmit() }),
          modifier = Modifier.weight(1f),
        )

        FilledIconButton(
          onClick = onSubmit,
          enabled = inputText.isNotBlank(),
          shape = CircleShape,
          colors =
            IconButtonDefaults.filledIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
              disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            ),
          modifier = Modifier.size(46.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ArrowUpward,
            contentDescription = "Log meal",
          )
        }
      }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CalTrackScreenPreview() {
  val sampleMeal =
    MealWithItems(
      meal =
        MealEntryEntity(
          id = 1,
          dateIso = LocalDate.now().toString(),
          createdAtEpochMs = System.currentTimeMillis(),
          rawInput = "200g chicken breast, 150g white rice, 1 bowl dal",
          status = MealStatus.RESOLVED,
          usedApi = true,
        ),
      items =
        listOf(
          MealItemEntity(
            id = 1,
            mealId = 1,
            name = "Chicken Breast",
            canonicalKey = "chicken breast|cooked",
            weightGrams = 200.0,
            kcalPer100g = 165.0,
            proteinPer100g = 31.0,
            prepState = "cooked",
            assumptionNote = "cooked boneless skinless",
            confidence = "high",
            source = ItemSource.GEMINI,
          ),
          MealItemEntity(
            id = 2,
            mealId = 1,
            name = "White Rice",
            canonicalKey = "white rice|cooked",
            weightGrams = 150.0,
            kcalPer100g = 130.0,
            proteinPer100g = 2.7,
            prepState = "cooked",
            assumptionNote = "cooked steamed",
            confidence = "high",
            source = ItemSource.GEMINI,
          ),
          MealItemEntity(
            id = 3,
            mealId = 1,
            name = "Toor Dal",
            canonicalKey = "toor dal|cooked",
            weightGrams = 150.0,
            kcalPer100g = 110.0,
            proteinPer100g = 7.0,
            prepState = "cooked",
            assumptionNote = "home-style moderate oil, 1 bowl=150g",
            confidence = "medium",
            source = ItemSource.GEMINI,
          ),
        ),
    )

  CalTrackTheme {
    CalTrackScreenContent(
      state =
        CalTrackUiState(
          meals = listOf(sampleMeal),
          dayTotalCalories = sampleMeal.totalCalories,
          dayTotalProteinGrams = sampleMeal.totalProteinGrams,
        ),
      onSelectDate = {},
      onShiftWeek = {},
      onShiftMonth = {},
      onToggleCalendarExpanded = {},
      onJumpToday = {},
      onOpenSettings = {},
      onOpenManualAdd = {},
      onInputTextChange = {},
      onApplyCacheSuggestion = {},
      onSubmitMeal = {},
      onItemClick = {},
      onRetryMeal = {},
      onResolveFailedManually = {},
      onRepeatMeal = {},
      onDeleteMeal = {},
      onDownloadAndInstallUpdate = {},
      onDismissUpdateBanner = {},
    )
  }
}
