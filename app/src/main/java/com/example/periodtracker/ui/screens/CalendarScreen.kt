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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Month navigation header
        Row(
            modifier = Modifier.fillMaxWidth(),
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

        // Calendar Grid Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Weekday headers (Monday = 1 .. Sunday = 7)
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

        // Legend Card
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
                    if (settings.showFertilityWindow) {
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

        Spacer(modifier = Modifier.height(64.dp))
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
            .heightIn(min = 48.dp)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .then(borderModifier)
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

@Preview(name = "Calendar Screen", showBackground = true)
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
