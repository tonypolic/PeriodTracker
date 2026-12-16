package com.example.periodtracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.Symptom
import com.example.periodtracker.domain.CyclePhase
import com.example.periodtracker.domain.CycleSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun CycleRingIndicator(
    summary: CycleSummary,
    showFertilityWindow: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val periodColor = MaterialTheme.colorScheme.primary
    val fertileColor = MaterialTheme.colorScheme.tertiary
    val indicatorColor = when (summary.cyclePhase) {
        CyclePhase.MENSTRUATION -> MaterialTheme.colorScheme.primary
        CyclePhase.FERTILE -> MaterialTheme.colorScheme.tertiary
        CyclePhase.FOLLICULAR, CyclePhase.LUTEAL -> MaterialTheme.colorScheme.secondary
        CyclePhase.NO_DATA -> MaterialTheme.colorScheme.outlineVariant
    }

    val totalDays = summary.averageCycleLength.coerceAtLeast(20)
    val periodDays = summary.averagePeriodLength.coerceIn(2, totalDays / 2)
    val currentDay = summary.currentCycleDay

    Box(
        modifier = modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(194.dp)) {
            val strokeWidth = 16.dp.toPx()
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)

            // Base ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )

            // Expected period segment (days 1..periodDays)
            val periodSweep = (periodDays.toFloat() / totalDays) * 360f
            drawArc(
                color = periodColor.copy(alpha = 0.35f),
                startAngle = -90f,
                sweepAngle = periodSweep,
                useCenter = false,
                style = stroke
            )

            // Fertile window arc (roughly days (total-19)..(total-13))
            if (showFertilityWindow && totalDays >= 20) {
                val fertileStartDay = (totalDays - 19).coerceAtLeast(periodDays + 1)
                val fertileEndDay = (totalDays - 13).coerceAtLeast(fertileStartDay + 1)
                val fertileStartAngle = -90f + ((fertileStartDay - 1).toFloat() / totalDays) * 360f
                val fertileSweep = ((fertileEndDay - fertileStartDay + 1).toFloat() / totalDays) * 360f
                drawArc(
                    color = fertileColor.copy(alpha = 0.40f),
                    startAngle = fertileStartAngle,
                    sweepAngle = fertileSweep,
                    useCenter = false,
                    style = stroke
                )
            }

            // Current progress arc
            if (currentDay != null) {
                val clampedDay = currentDay.coerceIn(1, totalDays)
                val progressSweep = (clampedDay.toFloat() / totalDays) * 360f
                drawArc(
                    color = indicatorColor,
                    startAngle = -90f,
                    sweepAngle = progressSweep,
                    useCenter = false,
                    style = stroke
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            if (currentDay != null) {
                Text(
                    text = "Ημέρα $currentDay",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = summary.cyclePhase.labelGr,
                    style = MaterialTheme.typography.labelLarge,
                    color = indicatorColor,
                    textAlign = TextAlign.Center
                )
                val subText = when {
                    summary.activePeriod != null ->
                        "${summary.activePeriod.durationDays()}η ημέρα περιόδου"
                    summary.daysUntilNextPeriod == null -> ""
                    summary.daysUntilNextPeriod > 1 ->
                        "Σε ${summary.daysUntilNextPeriod} ημέρες"
                    summary.daysUntilNextPeriod == 1 ->
                        "Αύριο η επόμενη"
                    summary.daysUntilNextPeriod == 0 ->
                        "Αναμένεται σήμερα"
                    else ->
                        "Καθυστέρηση ${-summary.daysUntilNextPeriod} ημ."
                }
                if (subText.isNotEmpty()) {
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            } else {
                Text(
                    text = "Καλώς ήρθατε",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Καταχωρήστε την περίοδό σας για προβλέψεις κύκλου",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowSelector(
    selected: FlowLevel,
    onSelect: (FlowLevel) -> Unit,
    modifier: Modifier = Modifier,
    includeNone: Boolean = false
) {
    val options = if (includeNone) FlowLevel.entries else FlowLevel.entries.filter { it != FlowLevel.NONE }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { level ->
            FilterChip(
                selected = selected == level,
                onClick = { onSelect(level) },
                label = { Text(level.labelGr) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymptomSelector(
    selected: Set<Symptom>,
    onToggle: (Symptom) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Symptom.entries.forEach { symptom ->
            val isSelected = symptom in selected
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(symptom) },
                label = { Text(symptom.labelGr) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodSelector(
    selected: Mood?,
    onSelect: (Mood?) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Mood.entries.forEach { mood ->
            val isSelected = selected == mood
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else mood) },
                label = { Text(mood.labelGr) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onConfirm(picked)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Επιλογή")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Άκυρο")
            }
        }
    ) {
        DatePicker(state = state)
    }
}
