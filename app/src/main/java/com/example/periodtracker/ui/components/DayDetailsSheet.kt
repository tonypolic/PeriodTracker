package com.example.periodtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.GreekDateFormatter
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailsSheet(
    date: LocalDate,
    periodOnDate: PeriodEntry?,
    activePeriod: PeriodEntry?,
    isPredictedPeriod: Boolean,
    isFertileDay: Boolean,
    existingDailyLog: DailyLog?,
    onDismiss: () -> Unit,
    onQuickStartPeriod: (LocalDate) -> Unit,
    onQuickEndPeriod: (LocalDate) -> Unit,
    onEditPeriod: (PeriodEntry) -> Unit,
    onOpenNewPeriodForDate: (LocalDate) -> Unit,
    onSaveDailyLog: (DailyLog) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var flowLevel by rememberSaveable(date, existingDailyLog, stateSaver = FlowLevelSaver) {
        mutableStateOf(existingDailyLog?.flowLevel ?: FlowLevel.NONE)
    }
    var symptoms by rememberSaveable(date, existingDailyLog, stateSaver = SymptomSetSaver) {
        mutableStateOf(existingDailyLog?.symptoms ?: emptySet())
    }
    var mood by rememberSaveable(date, existingDailyLog, stateSaver = NullableMoodSaver) {
        mutableStateOf(existingDailyLog?.mood)
    }
    var notes by rememberSaveable(date, existingDailyLog) {
        mutableStateOf(existingDailyLog?.notes ?: "")
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = GreekDateFormatter.formatFullDate(date),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Status Badges
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (periodOnDate != null) {
                    AssistChip(
                        onClick = {
                            onDismiss()
                            onEditPeriod(periodOnDate)
                        },
                        label = { Text("Περίοδος (${periodOnDate.flowLevel.shortLabelGr})") }
                    )
                } else if (isPredictedPeriod) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Εκτιμώμενη περίοδος") }
                    )
                }
                if (isFertileDay) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Γόνιμη ημέρα") }
                    )
                }
            }

            // Period quick actions for this day
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (periodOnDate != null) {
                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onEditPeriod(periodOnDate)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Επεξεργασία περιόδου")
                    }
                    if (periodOnDate.isOngoing && !date.isBefore(periodOnDate.startDate)) {
                        OutlinedButton(
                            onClick = {
                                onQuickEndPeriod(date)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Λήξη εδώ")
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = {
                            onQuickStartPeriod(date)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Έναρξη εδώ")
                    }
                    if (activePeriod != null && !date.isBefore(activePeriod.startDate)) {
                        OutlinedButton(
                            onClick = {
                                onQuickEndPeriod(date)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Λήξη εδώ")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenNewPeriodForDate(date)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Πλήρης καταχώρηση")
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Ημερήσια Στοιχεία",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Ροή ημέρας",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            FlowSelector(
                selected = flowLevel,
                onSelect = { flowLevel = it },
                includeNone = true
            )

            Text(
                text = "Συμπτώματα",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            SymptomSelector(
                selected = symptoms,
                onToggle = { s ->
                    symptoms = if (s in symptoms) symptoms - s else symptoms + s
                }
            )

            Text(
                text = "Διάθεση",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            MoodSelector(
                selected = mood,
                onSelect = { mood = it }
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Σημειώσεις ημέρας") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Κλείσιμο")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSaveDailyLog(
                            DailyLog(
                                date = date,
                                flowLevel = flowLevel,
                                symptoms = symptoms,
                                mood = mood,
                                notes = notes.trim()
                            )
                        )
                        onDismiss()
                    }
                ) {
                    Text("Αποθήκευση")
                }
            }
        }
    }
}
