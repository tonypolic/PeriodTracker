package com.example.periodtracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import com.example.periodtracker.ui.components.WindowLayoutMode
import com.example.periodtracker.ui.components.rememberWindowLayoutMode
import com.example.periodtracker.ui.theme.PeriodTrackerTheme
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    visibleMonth: YearMonth,
    today: LocalDate,
    periods: List<PeriodEntry>,
    dailyLogs: Map<LocalDate, DailyLog>,
    summary: CycleSummary,
    settings: CycleSettings,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToToday: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val layoutMode = rememberWindowLayoutMode()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (layoutMode == WindowLayoutMode.EXPANDED) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MonthNavigationHeader(
                        visibleMonth = visibleMonth,
                        today = today,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onGoToToday = onGoToToday,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                    CalendarGridCard(
                        visibleMonth = visibleMonth,
                        today = today,
                        periods = periods,
                        dailyLogs = dailyLogs,
                        summary = summary,
                        settings = settings,
                        onDayClick = onDayClick,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MonthInsightsCard(
                        visibleMonth = visibleMonth,
                        today = today,
                        periods = periods,
                        dailyLogs = dailyLogs,
                        summary = summary,
                        settings = settings,
                        onOpenTodayDetails = { onDayClick(today) }
                    )
                    CalendarLegendCard(showFertilityWindow = settings.showFertilityWindow)
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        } else {
            val maxColumnWidth = if (layoutMode == WindowLayoutMode.MEDIUM) 620.dp else 520.dp
            Column(
                modifier = Modifier
                    .widthIn(max = maxColumnWidth)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MonthNavigationHeader(
                    visibleMonth = visibleMonth,
                    today = today,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onGoToToday = onGoToToday
                )
                CalendarGridCard(
                    visibleMonth = visibleMonth,
                    today = today,
                    periods = periods,
                    dailyLogs = dailyLogs,
                    summary = summary,
                    settings = settings,
                    onDayClick = onDayClick
                )
                CalendarLegendCard(showFertilityWindow = settings.showFertilityWindow)
                Spacer(modifier = Modifier.height(64.dp))
            }
        }
    }
}

@Composable
private fun MonthNavigationHeader(
    visibleMonth: YearMonth,
    today: LocalDate,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = "Προηγούμενος μήνας"
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = GreekDateFormatter.formatMonthYear(visibleMonth),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (visibleMonth != YearMonth.from(today)) {
                TextButton(onClick = onGoToToday) {
                    Text("Σήμερα", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        IconButton(onClick = onNextMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Επόμενος μήνας"
            )
        }
    }
}

@Composable
private fun CalendarGridCard(
    visibleMonth: YearMonth,
    today: LocalDate,
    periods: List<PeriodEntry>,
    dailyLogs: Map<LocalDate, DailyLog>,
    summary: CycleSummary,
    settings: CycleSettings,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                GreekDateFormatter.weekdayShortLabels.forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val firstOfMonth = visibleMonth.atDay(1)
            val leadingEmptyCells = firstOfMonth.dayOfWeek.value - 1
            val daysInMonth = visibleMonth.lengthOfMonth()
            val totalCells = leadingEmptyCells + daysInMonth
            val rows = (totalCells + 6) / 7

            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNumber = cellIndex - leadingEmptyCells + 1
                        if (dayNumber in 1..daysInMonth) {
                            val date = visibleMonth.atDay(dayNumber)
                            val inPeriod = CycleCalculator.findPeriodForDate(date, periods, today) != null
                            val inPredicted = !inPeriod && CycleCalculator.isDateInPredictedPeriod(date, summary)
                            val inFertile = !inPeriod && CycleCalculator.isDateInFertileWindow(date, summary, settings)
                            val hasDailyLog = dailyLogs[date]?.let { !it.isEmpty } ?: false
                            val isToday = date == today

                            CalendarDayCell(
                                day = dayNumber,
                                isToday = isToday,
                                inPeriod = inPeriod,
                                inPredicted = inPredicted,
                                inFertile = inFertile,
                                hasDailyLog = hasDailyLog,
                                onClick = { onDayClick(date) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthInsightsCard(
    visibleMonth: YearMonth,
    today: LocalDate,
    periods: List<PeriodEntry>,
    dailyLogs: Map<LocalDate, DailyLog>,
    summary: CycleSummary,
    settings: CycleSettings,
    onOpenTodayDetails: () -> Unit
) {
    val daysInMonth = visibleMonth.lengthOfMonth()
    var periodDaysCount = 0
    var logsCount = 0
    for (day in 1..daysInMonth) {
        val d = visibleMonth.atDay(day)
        if (CycleCalculator.findPeriodForDate(d, periods, today) != null) periodDaysCount++
        if (dailyLogs[d]?.let { !it.isEmpty } == true) logsCount++
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Σύνοψη Μήνα",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenTodayDetails) {
                    Text("Σήμερα")
                }
            }

            Text(
                text = "• Ημέρες περιόδου στον μήνα: $periodDaysCount",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "• Ημερήσιες σημειώσεις στον μήνα: $logsCount",
                style = MaterialTheme.typography.bodyMedium
            )
            summary.nextPredictedStart?.let { nextStart ->
                Text(
                    text = "• Εκτιμώμενη επόμενη έναρξη: ${GreekDateFormatter.formatShortDate(nextStart)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (settings.showFertilityWindow && summary.fertileWindowStart != null && summary.fertileWindowEnd != null) {
                Text(
                    text = "• Γόνιμο παράθυρο: ${GreekDateFormatter.formatDayMonth(summary.fertileWindowStart)} – " +
                        GreekDateFormatter.formatDayMonth(summary.fertileWindowEnd),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarLegendCard(showFertilityWindow: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Υπόμνημα",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegendItem(
                    color = MaterialTheme.colorScheme.primary,
                    label = "Περίοδος"
                )
                LegendItem(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary,
                    label = "Εκτιμώμενη περίοδος"
                )
                if (showFertilityWindow) {
                    LegendItem(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        label = "Γόνιμες ημέρες"
                    )
                }
                LegendItem(
                    color = MaterialTheme.colorScheme.secondary,
                    isSmallDot = true,
                    label = "Συμπτώματα / Σημείωση"
                )
            }
            Text(
                text = "Πατήστε οποιαδήποτε ημέρα για να καταχωρήσετε στοιχεία, έναρξη ή λήξη περιόδου.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    isToday: Boolean,
    inPeriod: Boolean,
    inPredicted: Boolean,
    inFertile: Boolean,
    hasDailyLog: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        inPeriod -> MaterialTheme.colorScheme.primary
        inPredicted -> MaterialTheme.colorScheme.primaryContainer
        inFertile -> MaterialTheme.colorScheme.tertiaryContainer
        else -> Color.Transparent
    }
    val textColor = when {
        inPeriod -> MaterialTheme.colorScheme.onPrimary
        inPredicted -> MaterialTheme.colorScheme.onPrimaryContainer
        inFertile -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val dotColor = if (inPeriod) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val borderModifier = when {
        isToday -> Modifier.border(
            width = 2.dp,
            color = if (inPeriod) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
            shape = CircleShape
        )
        inPredicted -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            shape = CircleShape
        )
        else -> Modifier
    }

    Box(
        modifier = modifier
            .heightIn(min = 44.dp, max = 64.dp)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .then(borderModifier)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday || inPeriod) FontWeight.Bold else FontWeight.Normal,
            color = textColor
        )
        if (hasDailyLog) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(5.dp)
            ) {
                drawCircle(color = dotColor)
            }
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    borderColor: Color? = null,
    isSmallDot: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier.size(if (isSmallDot) 8.dp else 14.dp)
        ) {
            drawCircle(color = color)
            if (borderColor != null) {
                drawCircle(
                    color = borderColor,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(name = "Calendar Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Calendar Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "Calendar Desktop", device = Devices.DESKTOP, showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 12, 17)
    val periods = listOf(
        PeriodEntry(
            id = 1,
            startDate = today.minusDays(14),
            endDate = today.minusDays(10),
            flowLevel = FlowLevel.MEDIUM
        )
    )
    val settings = CycleSettings()
    val summary = CycleCalculator.calculateSummary(periods, settings, today)
    PeriodTrackerTheme {
        CalendarScreen(
            visibleMonth = YearMonth.from(today),
            today = today,
            periods = periods,
            dailyLogs = mapOf(today to DailyLog(today, symptoms = setOf(Symptom.CRAMPS))),
            summary = summary,
            settings = settings,
            onPreviousMonth = {},
            onNextMonth = {},
            onGoToToday = {},
            onDayClick = {}
        )
    }
}
