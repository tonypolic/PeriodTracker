package com.example.periodtracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import com.example.periodtracker.ui.components.CycleRingIndicator
import com.example.periodtracker.ui.components.WindowLayoutMode
import com.example.periodtracker.ui.components.rememberWindowLayoutMode
import com.example.periodtracker.ui.theme.PeriodTrackerTheme
import java.time.LocalDate

@Composable
fun TodayScreen(
    today: LocalDate,
    summary: CycleSummary,
    settings: CycleSettings,
    todayLog: DailyLog?,
    onQuickStartPeriod: () -> Unit,
    onQuickEndPeriod: () -> Unit,
    onNewPeriodClick: () -> Unit,
    onEditPeriodClick: (PeriodEntry) -> Unit,
    onOpenTodayDetails: () -> Unit,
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
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = GreekDateFormatter.formatFullDate(today),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CycleRingCard(
                        summary = summary,
                        settings = settings,
                        onQuickStartPeriod = onQuickStartPeriod,
                        onQuickEndPeriod = onQuickEndPeriod,
                        onNewPeriodClick = onNewPeriodClick,
                        onEditPeriodClick = onEditPeriodClick
                    )
                    if (summary.recordedCyclesCount > 0) {
                        CycleStabilityCard(summary = summary)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (summary.nextPredictedStart != null) {
                        PredictionsCard(summary = summary, settings = settings)
                    }
                    TodayDailyLogCard(
                        todayLog = todayLog,
                        onOpenTodayDetails = onOpenTodayDetails
                    )
                    summary.latestPeriod?.let { latest ->
                        LatestPeriodCard(
                            latest = latest,
                            today = today,
                            onEditPeriodClick = onEditPeriodClick
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        } else {
            val listState = rememberLazyListState()
            val maxColumnWidth = if (layoutMode == WindowLayoutMode.MEDIUM) 620.dp else 520.dp
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = maxColumnWidth)
                    .fillMaxWidth()
                    .fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = GreekDateFormatter.formatFullDate(today),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    CycleRingCard(
                        summary = summary,
                        settings = settings,
                        onQuickStartPeriod = onQuickStartPeriod,
                        onQuickEndPeriod = onQuickEndPeriod,
                        onNewPeriodClick = onNewPeriodClick,
                        onEditPeriodClick = onEditPeriodClick
                    )
                }
                if (summary.nextPredictedStart != null) {
                    item {
                        PredictionsCard(summary = summary, settings = settings)
                    }
                }
                item {
                    TodayDailyLogCard(
                        todayLog = todayLog,
                        onOpenTodayDetails = onOpenTodayDetails
                    )
                }
                summary.latestPeriod?.let { latest ->
                    item {
                        LatestPeriodCard(
                            latest = latest,
                            today = today,
                            onEditPeriodClick = onEditPeriodClick
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(64.dp))
                }
            }
        }
    }
}

@Composable
private fun CycleRingCard(
    summary: CycleSummary,
    settings: CycleSettings,
    onQuickStartPeriod: () -> Unit,
    onQuickEndPeriod: () -> Unit,
    onNewPeriodClick: () -> Unit,
    onEditPeriodClick: (PeriodEntry) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CycleRingIndicator(
                summary = summary,
                showFertilityWindow = settings.showFertilityWindow
            )

            val activePeriod = summary.activePeriod
            if (activePeriod != null && activePeriod.isOngoing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onQuickEndPeriod,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Stop, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Έληξε σήμερα")
                    }
                    OutlinedButton(
                        onClick = { onEditPeriodClick(activePeriod) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Επεξεργασία")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onQuickStartPeriod,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Ξεκίνησε σήμερα")
                    }
                    FilledTonalButton(
                        onClick = onNewPeriodClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Άλλη ημερ.")
                    }
                }
            }
        }
    }
}

@Composable
private fun PredictionsCard(
    summary: CycleSummary,
    settings: CycleSettings
) {
    val nextPredictedStart = summary.nextPredictedStart ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Εκτιμήσεις Κύκλου",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            val predictedEndText = summary.nextPredictedEnd
                ?.let { " – ${GreekDateFormatter.formatDayMonth(it)}" }
                .orEmpty()
            InfoRow(
                icon = {
                    Icon(
                        Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = "Επόμενη περίοδος",
                value = "${GreekDateFormatter.formatDayMonth(nextPredictedStart)}$predictedEndText"
            )

            if (settings.showFertilityWindow && summary.fertileWindowStart != null && summary.fertileWindowEnd != null) {
                InfoRow(
                    icon = {
                        Icon(
                            Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    },
                    title = "Εκτιμώμενες γόνιμες ημέρες",
                    value = "${GreekDateFormatter.formatDayMonth(summary.fertileWindowStart)} – " +
                        GreekDateFormatter.formatDayMonth(summary.fertileWindowEnd)
                )
            }

            InfoRow(
                icon = {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                title = "Μέση διάρκεια κύκλου / περιόδου",
                value = "${summary.averageCycleLength} ημ. / ${summary.averagePeriodLength} ημ."
            )
        }
    }
}

@Composable
private fun TodayDailyLogCard(
    todayLog: DailyLog?,
    onOpenTodayDetails: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Σημερινά Στοιχεία",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onOpenTodayDetails) {
                    Text(if (todayLog == null || todayLog.isEmpty) "Καταχώρηση" else "Επεξ. στοιχείων")
                }
            }

            if (todayLog == null || todayLog.isEmpty) {
                Text(
                    text = "Δεν έχετε καταχωρήσει ροή, συμπτώματα ή διάθεση για σήμερα.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (todayLog.flowLevel != FlowLevel.NONE) {
                    Text(
                        text = "Ροή: ${todayLog.flowLevel.labelGr}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (todayLog.symptoms.isNotEmpty()) {
                    Text(
                        text = "Συμπτώματα: ${todayLog.symptoms.joinToString(", ") { it.labelGr }}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                todayLog.mood?.let { mood ->
                    Text(
                        text = "Διάθεση: ${mood.labelGr}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (todayLog.notes.isNotBlank()) {
                    Text(
                        text = "Σημείωση: ${todayLog.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LatestPeriodCard(
    latest: PeriodEntry,
    today: LocalDate,
    onEditPeriodClick: (PeriodEntry) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Πιο πρόσφατη περίοδος",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { onEditPeriodClick(latest) }) {
                    Text("Επεξ. περιόδου")
                }
            }
            Text(
                text = GreekDateFormatter.formatPeriodRange(latest),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Διάρκεια: ${latest.durationDays(today)} ημέρες • Ροή: ${latest.flowLevel.labelGr}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (latest.symptoms.isNotEmpty()) {
                Text(
                    text = "Συμπτώματα: ${latest.symptoms.joinToString(", ") { it.labelGr }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CycleStabilityCard(summary: CycleSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Εικόνα Κύκλων",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            val rangeText = if (summary.minCycleLength != null && summary.maxCycleLength != null) {
                "${summary.minCycleLength}–${summary.maxCycleLength} ημ."
            } else {
                "—"
            }
            Text(
                text = "Καταγεγραμμένοι κύκλοι: ${summary.recordedCyclesCount} • Εύρος: $rangeText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: @Composable () -> Unit,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Preview(name = "Today Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Today Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "Today Desktop", device = Devices.DESKTOP, showBackground = true)
@Composable
private fun TodayScreenPreview() {
    val today = LocalDate.of(2026, 12, 17)
    val periods = listOf(
        PeriodEntry(
            id = 1,
            startDate = today.minusDays(11),
            endDate = today.minusDays(7),
            flowLevel = FlowLevel.MEDIUM,
            symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
            mood = Mood.CALM
        ),
        PeriodEntry(
            id = 2,
            startDate = today.minusDays(39),
            endDate = today.minusDays(35),
            flowLevel = FlowLevel.HEAVY
        )
    )
    val settings = CycleSettings()
    PeriodTrackerTheme {
        TodayScreen(
            today = today,
            summary = CycleCalculator.calculateSummary(periods, settings, today),
            settings = settings,
            todayLog = DailyLog(today, symptoms = setOf(Symptom.BLOATING), mood = Mood.HAPPY),
            onQuickStartPeriod = {},
            onQuickEndPeriod = {},
            onNewPeriodClick = {},
            onEditPeriodClick = {},
            onOpenTodayDetails = {}
        )
    }
}
