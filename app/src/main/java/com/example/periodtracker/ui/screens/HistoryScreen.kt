package com.example.periodtracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import com.example.periodtracker.ui.components.WindowLayoutMode
import com.example.periodtracker.ui.components.rememberWindowLayoutMode
import com.example.periodtracker.ui.theme.PeriodTrackerTheme
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun HistoryScreen(
    today: LocalDate,
    periods: List<PeriodEntry>,
    summary: CycleSummary,
    onAddPeriodClick: () -> Unit,
    onEditPeriodClick: (PeriodEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val sortedDesc = periods.sortedByDescending { it.startDate }
    val layoutMode = rememberWindowLayoutMode()
    val listState = rememberLazyListState()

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
                        .weight(0.85f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CycleStatsCard(
                        periodsCount = periods.size,
                        summary = summary
                    )
                    if (summary.cycleLengths.isNotEmpty()) {
                        RecentCyclesSummaryCard(summary = summary)
                    }
                    SymptomFrequencyCard(periods = periods)
                    Spacer(modifier = Modifier.height(16.dp))
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (sortedDesc.isEmpty()) {
                        item {
                            EmptyHistoryCard(onAddPeriodClick = onAddPeriodClick)
                        }
                    } else {
                        item {
                            Text(
                                text = "Καταχωρημένες Περίοδοι",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        itemsIndexed(
                            items = sortedDesc,
                            key = { _, item -> item.id }
                        ) { index, entry ->
                            val cycleDays = if (index > 0) {
                                val nextPeriodStart = sortedDesc[index - 1].startDate
                                ChronoUnit.DAYS.between(entry.startDate, nextPeriodStart).toInt()
                            } else {
                                null
                            }
                            PeriodHistoryCard(
                                entry = entry,
                                today = today,
                                cycleDaysUntilNext = cycleDays,
                                onEdit = { onEditPeriodClick(entry) }
                            )
                        }
                    }
                }
            }
        } else {
            val maxColumnWidth = if (layoutMode == WindowLayoutMode.MEDIUM) 620.dp else 520.dp
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = maxColumnWidth)
                    .fillMaxWidth()
                    .fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CycleStatsCard(
                        periodsCount = periods.size,
                        summary = summary
                    )
                }

                if (sortedDesc.isEmpty()) {
                    item {
                        EmptyHistoryCard(onAddPeriodClick = onAddPeriodClick)
                    }
                } else {
                    item {
                        Text(
                            text = "Καταχωρημένες Περίοδοι",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    itemsIndexed(
                        items = sortedDesc,
                        key = { _, item -> item.id }
                    ) { index, entry ->
                        val cycleDays = if (index > 0) {
                            val nextPeriodStart = sortedDesc[index - 1].startDate
                            ChronoUnit.DAYS.between(entry.startDate, nextPeriodStart).toInt()
                        } else {
                            null
                        }
                        PeriodHistoryCard(
                            entry = entry,
                            today = today,
                            cycleDaysUntilNext = cycleDays,
                            onEdit = { onEditPeriodClick(entry) }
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
private fun CycleStatsCard(
    periodsCount: Int,
    summary: CycleSummary
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Στατιστικά Κύκλου",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatBox(
                    label = "Μ.Ο. Κύκλου",
                    value = "${summary.averageCycleLength} ημ.",
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    label = "Μ.Ο. Περιόδου",
                    value = "${summary.averagePeriodLength} ημ.",
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    label = "Καταχωρήσεις",
                    value = "$periodsCount",
                    modifier = Modifier.weight(1f)
                )
            }
            if (summary.minCycleLength != null && summary.maxCycleLength != null) {
                Text(
                    text = "Εύρος κύκλου: ${summary.minCycleLength}–${summary.maxCycleLength} ημέρες (από ${summary.recordedCyclesCount} κύκλους)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RecentCyclesSummaryCard(summary: CycleSummary) {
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
            Text(
                text = "Διάρκεια Πρόσφατων Κύκλων",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = summary.cycleLengths.takeLast(6).reversed().joinToString(" • ") { "$it ημ." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SymptomFrequencyCard(periods: List<PeriodEntry>) {
    val counts = periods
        .flatMap { it.symptoms }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
    if (counts.isEmpty()) return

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
            Text(
                text = "Συχνότερα Συμπτώματα",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                counts.take(6).forEach { (symptom, count) ->
                    AssistChip(
                        onClick = {},
                        label = { Text("${symptom.labelGr} ($count)") }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(onAddPeriodClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Spa,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Δεν υπάρχουν καταχωρήσεις ακόμη",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Καταχωρήστε την πρώτη σας περίοδο για να βλέπετε ιστορικό και μέσους όρους.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(onClick = onAddPeriodClick) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text("Νέα καταχώρηση")
            }
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodHistoryCard(
    entry: PeriodEntry,
    today: LocalDate,
    cycleDaysUntilNext: Int?,
    onEdit: () -> Unit
) {
    Card(
        onClick = onEdit,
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = GreekDateFormatter.formatPeriodRange(entry),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val cycleLabel = cycleDaysUntilNext?.let { " • Κύκλος: $it ημ." } ?: ""
                    Text(
                        text = "Διάρκεια: ${entry.durationDays(today)} ημ.$cycleLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Επεξεργασία περιόδου ${GreekDateFormatter.formatPeriodRange(entry)}"
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SuggestionChip(
                    onClick = onEdit,
                    label = { Text("Ροή: ${entry.flowLevel.shortLabelGr}") }
                )
                entry.mood?.let { mood ->
                    AssistChip(
                        onClick = onEdit,
                        label = { Text(mood.labelGr) }
                    )
                }
                entry.symptoms.forEach { symptom ->
                    AssistChip(
                        onClick = onEdit,
                        label = { Text(symptom.labelGr) }
                    )
                }
            }

            if (entry.notes.isNotBlank()) {
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(name = "History Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "History Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "History Desktop", device = Devices.DESKTOP, showBackground = true)
@Composable
private fun HistoryScreenPreview() {
    val today = LocalDate.of(2026, 12, 17)
    val periods = listOf(
        PeriodEntry(
            id = 1,
            startDate = today.minusDays(10),
            endDate = today.minusDays(6),
            flowLevel = FlowLevel.MEDIUM,
            symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
            mood = Mood.CALM,
            notes = "Ήπιος πόνος την 1η μέρα"
        ),
        PeriodEntry(
            id = 2,
            startDate = today.minusDays(39),
            endDate = today.minusDays(34),
            flowLevel = FlowLevel.HEAVY
        )
    )
    PeriodTrackerTheme {
        HistoryScreen(
            today = today,
            periods = periods,
            summary = CycleCalculator.calculateSummary(periods, CycleSettings(), today),
            onAddPeriodClick = {},
            onEditPeriodClick = {}
        )
    }
}
