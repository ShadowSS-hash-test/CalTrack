package com.caltrack.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.caltrack.app.data.local.FoodCacheEntity
import com.caltrack.app.data.local.MealItemEntity
import com.caltrack.app.data.nutrition.NutritionMath
import com.caltrack.app.data.prefs.AppSettings
import com.caltrack.app.ui.main.UpdateUiState
import com.caltrack.app.ui.theme.LocalMacroColors
import kotlin.math.roundToInt
import java.util.Locale

private val PREP_OPTIONS = listOf("cooked", "raw", "boiled", "grilled", "dry", "packaged")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditItemSheet(
  item: MealItemEntity,
  onDismiss: () -> Unit,
  onSave: (MealItemEntity, Boolean) -> Unit,
  onDelete: (MealItemEntity) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val macroColors = LocalMacroColors.current

  var name by remember(item.id) { mutableStateOf(item.name) }
  var weightStr by remember(item.id) { mutableStateOf(formatNum(item.weightGrams)) }
  var kcal100Str by remember(item.id) { mutableStateOf(formatNum(item.kcalPer100g)) }
  var protein100Str by remember(item.id) { mutableStateOf(formatNum(item.proteinPer100g)) }
  var prepState by remember(item.id) { mutableStateOf(item.prepState.ifBlank { "cooked" }) }
  var assumptionNote by remember(item.id) { mutableStateOf(item.assumptionNote) }
  var saveToCache by remember(item.id) { mutableStateOf(true) }

  val weight = weightStr.toDoubleOrNull() ?: 0.0
  val kcal100 = kcal100Str.toDoubleOrNull() ?: 0.0
  val protein100 = protein100Str.toDoubleOrNull() ?: 0.0
  val previewKcal = NutritionMath.calculateCalories(weight, kcal100)
  val previewProtein = NutritionMath.calculateProtein(weight, protein100)
  val canSave = name.isNotBlank() && weight > 0.0 && kcal100 >= 0.0 && protein100 >= 0.0

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Edit Food Item", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { onDelete(item); onDismiss() }) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Remove", color = MaterialTheme.colorScheme.error)
        }
      }

      // Live Calculated Totals Preview
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Calculated Calories", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = "$previewKcal kcal",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = macroColors.calorie,
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Calculated Protein", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = NutritionMath.formatProtein(previewProtein),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = macroColors.protein,
            )
          }
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Food Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = weightStr,
          onValueChange = { weightStr = it },
          label = { Text("Weight (g)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = kcal100Str,
          onValueChange = { kcal100Str = it },
          label = { Text("kcal / 100g") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = protein100Str,
          onValueChange = { protein100Str = it },
          label = { Text("P (g) / 100g") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PREP_OPTIONS.forEach { state ->
          FilterChip(
            selected = prepState.equals(state, ignoreCase = true),
            onClick = { prepState = state },
            label = { Text(state) },
          )
        }
      }

      OutlinedTextField(
        value = assumptionNote,
        onValueChange = { assumptionNote = it },
        label = { Text("Assumption / Label Note") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Remember my macros", style = MaterialTheme.typography.titleMedium)
          Text(
            "Use these values automatically next time you log this food.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = saveToCache, onCheckedChange = { saveToCache = it })
      }

      Button(
        onClick = {
          onSave(
            item.copy(
              name = name.trim(),
              weightGrams = weight,
              kcalPer100g = kcal100,
              proteinPer100g = protein100,
              prepState = prepState,
              assumptionNote = assumptionNote.trim(),
            ),
            saveToCache,
          )
          onDismiss()
        },
        enabled = canSave,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Save Changes")
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualEntrySheet(
  initialName: String = "",
  title: String = "Manual Macro Entry",
  onDismiss: () -> Unit,
  onConfirm: (
    foodName: String,
    weightGrams: Double,
    kcalPer100g: Double,
    proteinPer100g: Double,
    prepState: String,
    saveToCache: Boolean,
  ) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val macroColors = LocalMacroColors.current

  var name by remember { mutableStateOf(initialName) }
  var usePer100gMode by remember { mutableStateOf(true) }
  var weightStr by remember { mutableStateOf("100") }
  var kcalInputStr by remember { mutableStateOf("") }
  var proteinInputStr by remember { mutableStateOf("") }
  var prepState by remember { mutableStateOf("cooked") }
  var saveToCache by remember { mutableStateOf(true) }

  val weight = weightStr.toDoubleOrNull() ?: 0.0
  val kcalInput = kcalInputStr.toDoubleOrNull() ?: -1.0
  val proteinInput = proteinInputStr.toDoubleOrNull() ?: -1.0

  val resolvedKcal100 =
    if (usePer100gMode) kcalInput
    else if (weight > 0.0 && kcalInput >= 0.0) (kcalInput / weight) * 100.0 else -1.0
  val resolvedProtein100 =
    if (usePer100gMode) proteinInput
    else if (weight > 0.0 && proteinInput >= 0.0) (proteinInput / weight) * 100.0 else -1.0

  val previewKcal = NutritionMath.calculateCalories(weight, resolvedKcal100.coerceAtLeast(0.0))
  val previewProtein = NutritionMath.calculateProtein(weight, resolvedProtein100.coerceAtLeast(0.0))
  val canSave = name.isNotBlank() && weight > 0.0 && resolvedKcal100 >= 0.0 && resolvedProtein100 >= 0.0

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleLarge)

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = usePer100gMode,
          onClick = { usePer100gMode = true },
          label = { Text("Per 100g + Weight") },
        )
        FilterChip(
          selected = !usePer100gMode,
          onClick = { usePer100gMode = false },
          label = { Text("Direct Totals") },
        )
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Food Name (e.g. Amul Paneer)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = weightStr,
          onValueChange = { weightStr = it },
          label = { Text("Weight (g)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = kcalInputStr,
          onValueChange = { kcalInputStr = it },
          label = { Text(if (usePer100gMode) "kcal / 100g" else "Total kcal") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = proteinInputStr,
          onValueChange = { proteinInputStr = it },
          label = { Text(if (usePer100gMode) "P (g) / 100g" else "Total P (g)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
        )
      }

      if (canSave) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
          ) {
            Text(
              "Total: $previewKcal kcal",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = macroColors.calorie,
            )
            Text(
              "Protein: ${NutritionMath.formatProtein(previewProtein)}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = macroColors.protein,
            )
          }
        }
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PREP_OPTIONS.forEach { state ->
          FilterChip(
            selected = prepState == state,
            onClick = { prepState = state },
            label = { Text(state) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Remember this food for next time", style = MaterialTheme.typography.bodyLarge)
        Switch(checked = saveToCache, onCheckedChange = { saveToCache = it })
      }

      Button(
        onClick = {
          onConfirm(name.trim(), weight, resolvedKcal100, resolvedProtein100, prepState, saveToCache)
          onDismiss()
        },
        enabled = canSave,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Log Meal")
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
  settings: AppSettings,
  foodCache: List<FoodCacheEntity>,
  appVersion: String,
  updateState: UpdateUiState,
  onDismiss: () -> Unit,
  onSaveApiKey: (String) -> Unit,
  onSaveModelId: (String) -> Unit,
  onResetQuota: () -> Unit,
  onDeleteCachedFood: (String) -> Unit,
  onCheckForUpdates: () -> Unit,
  onDownloadAndInstallUpdate: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val macroColors = LocalMacroColors.current

  var apiKeyInput by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
  var showApiKey by remember { mutableStateOf(false) }
  var modelIdInput by remember(settings.modelId) { mutableStateOf(settings.modelId) }
  var cacheSearch by remember { mutableStateOf("") }

  val filteredCache =
    remember(foodCache, cacheSearch) {
      if (cacheSearch.isBlank()) foodCache
      else foodCache.filter {
        it.displayName.contains(cacheSearch, ignoreCase = true) ||
          it.canonicalKey.contains(cacheSearch, ignoreCase = true)
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Settings", style = MaterialTheme.typography.titleLarge)

      // Gemini API Key
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Gemini API Key", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
          value = apiKeyInput,
          onValueChange = { apiKeyInput = it },
          placeholder = { Text("Paste your API key") },
          singleLine = true,
          visualTransformation =
            if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showApiKey = !showApiKey }) {
              Icon(
                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = "Toggle API key visibility",
              )
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = { onSaveApiKey(apiKeyInput) },
            enabled = apiKeyInput != settings.apiKey,
            shape = RoundedCornerShape(10.dp),
          ) {
            Text("Save Key")
          }
        }
      }

      HorizontalDivider()

      // Model ID Config (plain text field only)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Model ID", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
          value = modelIdInput,
          onValueChange = { modelIdInput = it },
          placeholder = { Text("gemini-helium") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (modelIdInput.trim() != settings.modelId) {
          Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { onSaveModelId(modelIdInput) },
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("Save Model")
            }
          }
        }
      }

      HorizontalDivider()

      // Daily Usage Counter
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            "Today's Lookups: ${settings.dailyApiCallsUsed} / ${settings.dailyQuotaLimit}",
            style = MaterialTheme.typography.titleMedium,
          )
          TextButton(onClick = onResetQuota) { Text("Reset") }
        }
        LinearProgressIndicator(
          progress = {
            (settings.dailyApiCallsUsed.toFloat() / settings.dailyQuotaLimit.coerceAtLeast(1))
              .coerceIn(0f, 1f)
          },
          modifier = Modifier.fillMaxWidth().height(6.dp),
        )
      }

      HorizontalDivider()

      // Saved Foods (simple, non-technical view)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Saved Foods (${foodCache.size})",
          style = MaterialTheme.typography.titleMedium,
        )
        if (foodCache.isNotEmpty()) {
          OutlinedTextField(
            value = cacheSearch,
            onValueChange = { cacheSearch = it },
            placeholder = { Text("Search saved foods...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(filteredCache, key = { it.canonicalKey }) { food ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = food.displayName,
                        style = MaterialTheme.typography.titleMedium,
                      )
                      if (food.isUserVerified) {
                        Icon(
                          Icons.Rounded.CheckCircle,
                          contentDescription = "Edited by you",
                          tint = macroColors.protein,
                          modifier = Modifier.size(14.dp),
                        )
                      }
                    }
                    Text(
                      text =
                        "${formatNum(food.kcalPer100g)} kcal · ${formatNum(food.proteinPer100g)}g protein per 100g",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { onDeleteCachedFood(food.canonicalKey) },
                    modifier = Modifier.size(32.dp),
                  ) {
                    Icon(
                      Icons.Rounded.DeleteOutline,
                      contentDescription = "Remove saved food",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        } else {
          Text(
            "Foods you log or edit will appear here automatically.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      HorizontalDivider()

      // App Updates
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("App Updates", style = MaterialTheme.typography.titleMedium)
            Text(
              "Current version: v$appVersion",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          OutlinedButton(
            onClick = onCheckForUpdates,
            enabled =
              updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading,
            shape = RoundedCornerShape(10.dp),
          ) {
            if (updateState is UpdateUiState.Checking) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Checking...")
            } else {
              Text("Check for updates")
            }
          }
        }

        when (updateState) {
          is UpdateUiState.UpToDate -> {
            Text(
              "You're up to date.",
              style = MaterialTheme.typography.bodyMedium,
              color = macroColors.protein,
            )
          }
          is UpdateUiState.Error -> {
            Text(
              updateState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
          is UpdateUiState.Available -> {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  "New version available: v${updateState.release.versionName}",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (updateState.release.releaseNotes.isNotBlank()) {
                  Text(
                    updateState.release.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 4,
                  )
                }
                Button(
                  onClick = onDownloadAndInstallUpdate,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    Icons.Rounded.SystemUpdateAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Download & Install")
                }
              }
            }
          }
          is UpdateUiState.Downloading -> {
            val pct = (updateState.progress * 100f).roundToInt()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                "Downloading v${updateState.release.versionName}... $pct%",
                style = MaterialTheme.typography.bodyMedium,
              )
              LinearProgressIndicator(
                progress = { updateState.progress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
              )
            }
          }
          is UpdateUiState.ReadyToInstall -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              if (updateState.needsPermissionHint) {
                Text(
                  "Allow \"Install unknown apps\" for CalTrack in Android Settings, then tap Install.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Button(
                onClick = onDownloadAndInstallUpdate,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("Install v${updateState.release.versionName}")
              }
            }
          }
          UpdateUiState.Idle, UpdateUiState.Checking -> Unit
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

private fun formatNum(value: Double): String {
  return if (value % 1.0 == 0.0) value.toInt().toString()
  else String.format(Locale.US, "%.1f", value)
}
