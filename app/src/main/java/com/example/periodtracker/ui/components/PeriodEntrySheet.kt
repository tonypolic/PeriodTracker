package com.example.periodtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.GreekDateFormatter
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodEntrySheet(
    existingEntry: PeriodEntry?,
    defaultStartDate: LocalDate,
    defaultPeriodLengthDays: Int,
    onDismiss: () -> Unit,
    onSave: (PeriodEntry) -> Unit,
    onDelete: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val entryKey = existingEntry?.id ?: -1L

    var startDate by rememberSaveable(entryKey, defaultStartDate, stateSaver = LocalDateSaver) {
        mutableStateOf(existingEntry?.startDate ?: defaultStartDate)
    }
    var isOngoing by rememberSaveable(entryKey) {
        mutableStateOf(existingEntry?.isOngoing ?: false)
    }
    var endDate by rememberSaveable(entryKey, defaultStartDate, defaultPeriodLengthDays, stateSaver = LocalDateSaver) {
        mutableStateOf(
            existingEntry?.endDate
                ?: defaultStartDate.plusDays((defaultPeriodLengthDays - 1).coerceAtLeast(0).toLong())
        )
    }
    var flowLevel by rememberSaveable(entryKey, stateSaver = FlowLevelSaver) {
        mutableStateOf(existingEntry?.flowLevel ?: FlowLevel.MEDIUM)
    }
    var symptoms by rememberSaveable(entryKey, stateSaver = SymptomSetSaver) {
        mutableStateOf(existingEntry?.symptoms ?: emptySet())
    }
    var mood by rememberSaveable(entryKey, stateSaver = NullableMoodSaver) {
        mutableStateOf(existingEntry?.mood)
    }
    var notes by rememberSaveable(entryKey) {
        mutableStateOf(existingEntry?.notes ?: "")
    }

    var showStartPicker by rememberSaveable { mutableStateOf(false) }
    var showEndPicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (existingEntry == null) "Καταχώρηση Περιόδου" else "Επεξεργασία Περιόδου",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // Start & End Date Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ημερομηνίες",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Έναρξη: ${GreekDateFormatter.formatFullDate(startDate)}")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Η περίοδος είναι σε εξέλιξη",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Ενεργοποιήστε αν δεν έχει ολοκληρωθεί ακόμη",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isOngoing,
                        onCheckedChange = { isOngoing = it }
                    )
                }

                if (!isOngoing) {
                    val safeEndDate = if (endDate.isBefore(startDate)) startDate else endDate
                    val duration = ChronoUnit.DAYS.between(startDate, safeEndDate).toInt() + 1

                    OutlinedButton(
                        onClick = { showEndPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Λήξη: ${GreekDateFormatter.formatFullDate(safeEndDate)} ($duration ημ.)")
                    }
                }
            }

            HorizontalDivider()

            // Flow Level
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ένταση Ροής",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowSelector(
                    selected = flowLevel,
                    onSelect = { flowLevel = it }
                )
            }

            // Symptoms
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Συμπτώματα",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                SymptomSelector(
                    selected = symptoms,
                    onToggle = { symptom ->
                        symptoms = if (symptom in symptoms) symptoms - symptom else symptoms + symptom
                    }
                )
            }

            // Mood
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Διάθεση",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                MoodSelector(
                    selected = mood,
                    onSelect = { mood = it }
                )
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Σημειώσεις (προαιρετικά)") },
                placeholder = { Text("Π.χ. φάρμακα, ένταση πόνου, παρατηρήσεις...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingEntry != null) {
                    TextButton(
                        onClick = { showDeleteConfirm = true }
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Διαγραφή",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Διαγραφή", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text("Άκυρο")
                }
                Button(
                    onClick = {
                        val finalEnd = if (isOngoing) {
                            null
                        } else {
                            if (endDate.isBefore(startDate)) startDate else endDate
                        }
                        onSave(
                            PeriodEntry(
                                id = existingEntry?.id ?: 0L,
                                startDate = startDate,
                                endDate = finalEnd,
                                flowLevel = flowLevel,
                                symptoms = symptoms,
                                mood = mood,
                                notes = notes.trim()
                            )
                        )
                    }
                ) {
                    Text("Αποθήκευση")
                }
            }
        }
    }

    if (showStartPicker) {
        LocalDatePickerDialog(
            initialDate = startDate,
            onDismiss = { showStartPicker = false },
            onConfirm = { picked ->
                startDate = picked
                if (endDate.isBefore(picked)) {
                    endDate = picked.plusDays((defaultPeriodLengthDays - 1).coerceAtLeast(0).toLong())
                }
                showStartPicker = false
            }
        )
    }

    if (showEndPicker) {
        LocalDatePickerDialog(
            initialDate = if (endDate.isBefore(startDate)) startDate else endDate,
            onDismiss = { showEndPicker = false },
            onConfirm = { picked ->
                endDate = if (picked.isBefore(startDate)) startDate else picked
                showEndPicker = false
            }
        )
    }

    if (showDeleteConfirm && existingEntry != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Διαγραφή καταχώρησης;") },
            text = { Text("Η καταχώρηση περιόδου (${GreekDateFormatter.formatPeriodRange(existingEntry)}) θα διαγραφεί οριστικά.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingEntry.id)
                    }
                ) {
                    Text("Διαγραφή", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Άκυρο")
                }
            }
        )
    }
}
