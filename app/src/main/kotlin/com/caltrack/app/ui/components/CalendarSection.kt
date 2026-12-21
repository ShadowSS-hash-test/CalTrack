package com.caltrack.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caltrack.app.data.DailySummary
import com.caltrack.app.data.nutrition.NutritionMath
import com.caltrack.app.ui.main.PeriodAverage
import com.caltrack.app.ui.theme.LocalMacroColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun CalendarHeaderSection(
  selectedDate: LocalDate,
  visibleMonth: YearMonth,
  isExpanded: Boolean,
  dailySummaries: Map<String, DailySummary>,
  weeklyAverage: PeriodAverage,
  monthlyAverage: PeriodAverage,
  apiCallsUsed: Int,
  apiQuotaLimit: Int,
  onSelectDate: (LocalDate) -> Unit,
  onShiftWeek: (Long) -> Unit,
  onShiftMonth: (Long) -> Unit,
  onToggleExpand: () -> Unit,
  onJumpToday: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val today = LocalDate.now()

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
      // Top navigation row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onToggleExpand)
              .padding(horizontal = 6.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = visibleMonth.format(MONTH_YEAR_FMT),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.width(2.dp))
          Icon(
            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (isExpanded) "Collapse calendar" else "Expand calendar",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (selectedDate != today) {
            Surface(
              onClick = onJumpToday,
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "Today",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }

          Surface(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "$apiCallsUsed/$apiQuotaLimit",
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (apiCallsUsed >= apiQuotaLimit) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Collapsible Week Strip <-> Full Month Grid
      AnimatedContent(
        targetState = isExpanded,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "calendar_mode",
      ) { expanded ->
        if (!expanded) {
          WeekStripCalendar(
            selectedDate = selectedDate,
            today = today,
            dailySummaries = dailySummaries,
            onSelectDate = onSelectDate,
            onPrevWeek = { onShiftWeek(-1) },
            onNextWeek = { onShiftWeek(1) },
          )
        } else {
          MonthGridCalendar(
            visibleMonth = visibleMonth,
            selectedDate = selectedDate,
            today = today,
            dailySummaries = dailySummaries,
            weeklyAverage = weeklyAverage,
            monthlyAverage = monthlyAverage,
            onSelectDate = onSelectDate,
            onPrevMonth = { onShiftMonth(-1) },
            onNextMonth = { onShiftMonth(1) },
          )
        }
      }
    }
  }
}

@Composable
private fun WeekStripCalendar(
  selectedDate: LocalDate,
  today: LocalDate,
  dailySummaries: Map<String, DailySummary>,
  onSelectDate: (LocalDate) -> Unit,
  onPrevWeek: () -> Unit,
  onNextWeek: () -> Unit,
) {
  // Rolling 7-day window anchored so no future dates are ever shown.
  val daysAgo = java.time.temporal.ChronoUnit.DAYS.between(selectedDate, today).coerceAtLeast(0L)
  val weekOffset = daysAgo / 7L
  val windowEnd = today.minusDays(weekOffset * 7L)
  val days = (6L downTo 0L).map { windowEnd.minusDays(it) }
  val canGoNext = windowEnd.isBefore(today)

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onPrevWeek, modifier = Modifier.size(28.dp)) {
      Icon(
        imageVector = Icons.Rounded.ChevronLeft,
        contentDescription = "Previous 7 days",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }

    Row(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      days.forEach { date ->
        val summary = dailySummaries[date.toString()]
        val dayLetter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.US)
        WeekDayCell(
          dayLabel = dayLetter,
          date = date,
          isSelected = date == selectedDate,
          isToday = date == today,
          summary = summary,
          onClick = { onSelectDate(date) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    IconButton(
      onClick = onNextWeek,
      enabled = canGoNext,
      modifier = Modifier.size(28.dp).alpha(if (canGoNext) 1f else 0.25f),
    ) {
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = "Next 7 days",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun WeekDayCell(
  dayLabel: String,
  date: LocalDate,
  isSelected: Boolean,
  isToday: Boolean,
  summary: DailySummary?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val macroColors = LocalMacroColors.current
  val loggedSummary = summary?.takeIf { it.totalCalories > 0 || it.totalProteinGrams > 0.0 }

  val containerColor =
    when {
      isSelected -> MaterialTheme.colorScheme.primary
      else -> Color.Transparent
    }
  val dateTextColor =
    when {
      isSelected -> MaterialTheme.colorScheme.onPrimary
      isToday -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.onSurface
    }

  Column(
    modifier =
      modifier
        .padding(horizontal = 2.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(containerColor)
        .then(
          if (isToday && !isSelected) {
            Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
          } else {
            Modifier
          }
        )
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = dayLabel,
      style = MaterialTheme.typography.labelSmall,
      color =
        if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = date.dayOfMonth.toString(),
      style =
        MaterialTheme.typography.titleMedium.copy(
          fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
        ),
      color = dateTextColor,
    )
    Spacer(modifier = Modifier.height(3.dp))
    if (loggedSummary != null) {
      Text(
        text = "${loggedSummary.totalCalories}",
        fontSize = 9.sp,
        lineHeight = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f) else macroColors.calorie,
        maxLines = 1,
        overflow = TextOverflow.Clip,
      )
    } else {
      Box(modifier = Modifier.size(4.dp))
    }
  }
}

@Composable
private fun MonthGridCalendar(
  visibleMonth: YearMonth,
  selectedDate: LocalDate,
  today: LocalDate,
  dailySummaries: Map<String, DailySummary>,
  weeklyAverage: PeriodAverage,
  monthlyAverage: PeriodAverage,
  onSelectDate: (LocalDate) -> Unit,
  onPrevMonth: () -> Unit,
  onNextMonth: () -> Unit,
) {
  val macroColors = LocalMacroColors.current
  val currentMonth = YearMonth.from(today)
  val canGoNextMonth = visibleMonth.isBefore(currentMonth)

  val firstDayOfMonth = visibleMonth.atDay(1)
  val leadingBlanks = (firstDayOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
  // Stop rendering at today for the current month so no future dates are displayed.
  val lastVisibleDay =
    if (visibleMonth == currentMonth) today.dayOfMonth else visibleMonth.lengthOfMonth()
  val totalCells = ((leadingBlanks + lastVisibleDay + 6) / 7) * 7

  Column(modifier = Modifier.fillMaxWidth()) {
    // Month switcher + weekday headers
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onPrevMonth, modifier = Modifier.size(32.dp)) {
        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
      }
      Row(modifier = Modifier.weight(1f)) {
        DAY_LABELS.forEach { label ->
          Text(
            text = label,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      IconButton(
        onClick = onNextMonth,
        enabled = canGoNextMonth,
        modifier = Modifier.size(32.dp).alpha(if (canGoNextMonth) 1f else 0.25f),
      ) {
        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
      }
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Weeks grid (only dates <= today)
    for (row in 0 until (totalCells / 7)) {
      Row(modifier = Modifier.fillMaxWidth()) {
        for (col in 0 until 7) {
          val cellIndex = row * 7 + col
          val dayNumber = cellIndex - leadingBlanks + 1
          if (dayNumber < 1 || dayNumber > lastVisibleDay) {
            Spacer(modifier = Modifier.weight(1f).height(48.dp))
          } else {
            val date = visibleMonth.atDay(dayNumber)
            val loggedSummary =
              dailySummaries[date.toString()]?.takeIf {
                it.totalCalories > 0 || it.totalProteinGrams > 0.0
              }
            val isSelected = date == selectedDate
            val isToday = date == today

            Column(
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .padding(1.5.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(
                    when {
                      isSelected -> MaterialTheme.colorScheme.primary
                      loggedSummary != null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                      else -> Color.Transparent
                    }
                  )
                  .then(
                    if (isToday && !isSelected) {
                      Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                    } else {
                      Modifier
                    }
                  )
                  .clickable { onSelectDate(date) }
                  .padding(vertical = 3.dp, horizontal = 2.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = dayNumber.toString(),
                style =
                  MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                  ),
                color =
                  when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                  },
              )
              if (loggedSummary != null) {
                Text(
                  text = "${loggedSummary.totalCalories}",
                  fontSize = 8.5.sp,
                  lineHeight = 9.sp,
                  fontWeight = FontWeight.SemiBold,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    else macroColors.calorie,
                  maxLines = 1,
                )
                Text(
                  text = "${loggedSummary.totalProteinGrams.toInt()}g",
                  fontSize = 8.sp,
                  lineHeight = 9.sp,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                    else macroColors.protein,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Compact Weekly & Monthly Averages Strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AveragePill(
        title = "7d Avg",
        avg = weeklyAverage,
        modifier = Modifier.weight(1f),
      )
      AveragePill(
        title = "Month Avg",
        avg = monthlyAverage,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun AveragePill(
  title: String,
  avg: PeriodAverage,
  modifier: Modifier = Modifier,
) {
  val macroColors = LocalMacroColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = if (avg.loggedDays > 0) "${avg.loggedDays}d logged" else "No logs",
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
      }
      if (avg.loggedDays > 0) {
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "${avg.avgCalories} kcal",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = macroColors.calorie,
          )
          Text(
            text = "${NutritionMath.formatProtein(avg.avgProteinGrams)} protein",
            style = MaterialTheme.typography.labelSmall,
            color = macroColors.protein,
          )
        }
      } else {
        Text(
          text = "—",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
