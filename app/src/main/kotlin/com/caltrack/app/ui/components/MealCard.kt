package com.caltrack.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caltrack.app.data.local.MealItemEntity
import com.caltrack.app.data.local.MealStatus
import com.caltrack.app.data.local.MealWithItems
import com.caltrack.app.data.nutrition.NutritionMath
import com.caltrack.app.ui.theme.LocalMacroColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

@Composable
fun MealCard(
  mealWithItems: MealWithItems,
  onItemClick: (MealItemEntity) -> Unit,
  onRetry: () -> Unit,
  onResolveManually: () -> Unit,
  onRepeatMeal: () -> Unit,
  onDeleteMeal: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val meal = mealWithItems.meal
  val items = mealWithItems.items
  val macroColors = LocalMacroColors.current
  val timeText =
    Instant.ofEpochMilli(meal.createdAtEpochMs)
      .atZone(ZoneId.systemDefault())
      .format(TIME_FMT)

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
      // Header Row: Time + Status Badge + Meal Subtotal + Actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = timeText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          when {
            meal.status == MealStatus.PENDING -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(12.dp),
                  strokeWidth = 1.8.dp,
                )
                Text(
                  text = "Estimating...",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            meal.status == MealStatus.MANUAL -> {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "Manual",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (items.isNotEmpty()) {
            Text(
              text = "${mealWithItems.totalCalories} kcal",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = macroColors.calorie,
            )
            Text(
              text = " · ",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${NutritionMath.formatProtein(mealWithItems.totalProteinGrams)} P",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = macroColors.protein,
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onRepeatMeal, modifier = Modifier.size(28.dp)) {
              Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Log this meal again",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
              )
            }
          }

          IconButton(onClick = onDeleteMeal, modifier = Modifier.size(28.dp)) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Delete meal",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }

      // Raw prompt preview while pending or failed (or if no parsed items yet)
      if (items.isEmpty() || meal.status == MealStatus.PENDING || meal.status == MealStatus.FAILED) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = meal.rawInput,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      // Failed State Banner
      if (meal.status == MealStatus.FAILED) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp).padding(top = 1.dp),
              )
              Text(
                text = meal.errorMessage ?: "Could not estimate macros.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(8.dp),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
                modifier = Modifier.height(32.dp),
              ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Retry", style = MaterialTheme.typography.labelMedium)
              }
              TextButton(
                onClick = onResolveManually,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(32.dp),
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Enter manually", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }

      // Parsed Items Breakdown
      if (items.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        items.forEachIndexed { index, item ->
          if (index > 0) {
            HorizontalDivider(
              modifier = Modifier.padding(vertical = 6.dp),
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
          }
          MealItemRow(item = item, onClick = { onItemClick(item) })
        }
      }
    }
  }
}

@Composable
private fun MealItemRow(
  item: MealItemEntity,
  onClick: () -> Unit,
) {
  val macroColors = LocalMacroColors.current

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 3.dp, horizontal = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Text(
          text = NutritionMath.formatWeight(item.weightGrams),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (item.assumptionNote.isNotBlank()) {
        Spacer(modifier = Modifier.height(3.dp))
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = item.assumptionNote,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = "${item.calories} kcal",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = macroColors.calorie,
      )
      Text(
        text = "${NutritionMath.formatProtein(item.proteinGrams)} P",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = macroColors.protein,
      )
    }
  }
}
