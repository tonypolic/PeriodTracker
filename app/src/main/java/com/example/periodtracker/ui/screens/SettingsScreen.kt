package com.example.periodtracker.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import com.example.periodtracker.notifications.PeriodReminderScheduler
import com.example.periodtracker.ui.theme.PeriodTrackerTheme

@Composable
fun SettingsScreen(
    settings: CycleSettings,
    periods: List<PeriodEntry>,
    summary: CycleSummary,
    onUpdateSettings: (CycleSettings) -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingTestNotification by remember { mutableStateOf(false) }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingTestNotification) {
                pendingTestNotification = false
                PeriodReminderScheduler.showReminderNotification(
                    context = context,
                    predictedStart = summary.nextPredictedStart,
                    isTest = true
                )
            }
            if (!settings.reminderEnabled) {
                onUpdateSettings(settings.copy(reminderEnabled = true))
                onShowMessage("Η υπενθύμιση ενεργοποιήθηκε")
            }
        } else {
            pendingTestNotification = false
            showPermissionDeniedDialog = true
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 500.dp)
            .fillMaxWidth()
            .fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Ειδοποιήσεις Υπενθύμισης",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Υπενθύμιση πριν την περίοδο",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Αποστολή ειδοποίησης πριν την εκτιμώμενη έναρξη",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.reminderEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    onUpdateSettings(settings.copy(reminderEnabled = false))
                                    onShowMessage("Η υπενθύμιση απενεργοποιήθηκε")
                                } else if (PeriodReminderScheduler.hasNotificationPermission(context)) {
                                    onUpdateSettings(settings.copy(reminderEnabled = true))
                                    onShowMessage("Η υπενθύμιση ενεργοποιήθηκε")
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingTestNotification = false
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateSettings(settings.copy(reminderEnabled = true))
                                }
                            }
                        )
                    }

                    if (settings.reminderEnabled) {
                        HorizontalDivider()

                        StepperSettingRow(
                            title = "Ημέρες πριν την έναρξη",
                            subtitle = "Πόσες ημέρες νωρίτερα να έρχεται η ειδοποίηση",
                            valueText = "${settings.reminderDaysBefore} ημ.",
                            onDecrease = {
                                if (settings.reminderDaysBefore > 1) {
                                    onUpdateSettings(
                                        settings.copy(reminderDaysBefore = settings.reminderDaysBefore - 1)
                                    )
                                }
                            },
                            onIncrease = {
                                if (settings.reminderDaysBefore < 7) {
                                    onUpdateSettings(
                                        settings.copy(reminderDaysBefore = settings.reminderDaysBefore + 1)
                                    )
                                }
                            }
                        )

                        HorizontalDivider()

                        val hourLabel = "${settings.reminderHour.toString().padStart(2, '0')}:00"
                        StepperSettingRow(
                            title = "Ώρα ειδοποίησης",
                            subtitle = "Επιθυμητή ώρα αποστολής της υπενθύμισης",
                            valueText = hourLabel,
                            onDecrease = {
                                if (settings.reminderHour > 6) {
                                    onUpdateSettings(
                                        settings.copy(reminderHour = settings.reminderHour - 1)
                                    )
                                }
                            },
                            onIncrease = {
                                if (settings.reminderHour < 22) {
                                    onUpdateSettings(
                                        settings.copy(reminderHour = settings.reminderHour + 1)
                                    )
                                }
                            }
                        )

                        val nextPlan = PeriodReminderScheduler.calculateNextReminderPlan(
                            summary = summary,
                            settings = settings,
                            lastNotifiedPredictedStartIso = null
                        )
                        val scheduleText = if (nextPlan != null) {
                            val d = GreekDateFormatter.formatShortDate(nextPlan.triggerDateTime.toLocalDate())
                            val h = "${nextPlan.triggerDateTime.hour.toString().padStart(2, '0')}:00"
                            "Επόμενη υπενθύμιση: $d στις $h"
                        } else {
                            "Καταχωρήστε μία περίοδο για να προγραμματιστεί υπενθύμιση."
                        }
                        Text(
                            text = scheduleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedButton(
                            onClick = {
                                if (PeriodReminderScheduler.hasNotificationPermission(context)) {
                                    val sent = PeriodReminderScheduler.showReminderNotification(
                                        context = context,
                                        predictedStart = summary.nextPredictedStart,
                                        isTest = true
                                    )
                                    if (sent) {
                                        onShowMessage("Στάλθηκε δοκιμαστική ειδοποίηση")
                                    }
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingTestNotification = true
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Δοκιμαστική ειδοποίηση")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Παράμετροι Κύκλου",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    StepperSettingRow(
                        title = "Προεπιλεγμένη διάρκεια κύκλου",
                        subtitle = "Χρησιμοποιείται όταν δεν υπάρχουν αρκετά ιστορικά δεδομένα",
                        valueText = "${settings.defaultCycleLengthDays} ημ.",
                        onDecrease = {
                            if (settings.defaultCycleLengthDays > 20) {
                                onUpdateSettings(
                                    settings.copy(defaultCycleLengthDays = settings.defaultCycleLengthDays - 1)
                                )
                            }
                        },
                        onIncrease = {
                            if (settings.defaultCycleLengthDays < 45) {
                                onUpdateSettings(
                                    settings.copy(defaultCycleLengthDays = settings.defaultCycleLengthDays + 1)
                                )
                            }
                        }
                    )

                    HorizontalDivider()

                    StepperSettingRow(
                        title = "Προεπιλεγμένη διάρκεια περιόδου",
                        subtitle = "Τυπική διάρκεια ημερών περιόδου",
                        valueText = "${settings.defaultPeriodLengthDays} ημ.",
                        onDecrease = {
                            if (settings.defaultPeriodLengthDays > 2) {
                                onUpdateSettings(
                                    settings.copy(defaultPeriodLengthDays = settings.defaultPeriodLengthDays - 1)
                                )
                            }
                        },
                        onIncrease = {
                            if (settings.defaultPeriodLengthDays < 12) {
                                onUpdateSettings(
                                    settings.copy(defaultPeriodLengthDays = settings.defaultPeriodLengthDays + 1)
                                )
                            }
                        }
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Εμφάνιση γόνιμων ημερών",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Στατιστική εκτίμηση ωορρηξίας και γόνιμου παραθύρου",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.showFertilityWindow,
                            onCheckedChange = { enabled ->
                                onUpdateSettings(settings.copy(showFertilityWindow = enabled))
                            }
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Ειδοποιήσεις Υπενθύμισης",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Υπενθύμιση πριν την περίοδο",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Αποστολή ειδοποίησης πριν την εκτιμώμενη έναρξη",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.reminderEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    onUpdateSettings(settings.copy(reminderEnabled = false))
                                    onShowMessage("Η υπενθύμιση απενεργοποιήθηκε")
                                } else if (PeriodReminderScheduler.hasNotificationPermission(context)) {
                                    onUpdateSettings(settings.copy(reminderEnabled = true))
                                    onShowMessage("Η υπενθύμιση ενεργοποιήθηκε")
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingTestNotification = false
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateSettings(settings.copy(reminderEnabled = true))
                                }
                            }
                        )
                    }

                    if (settings.reminderEnabled) {
                        HorizontalDivider()

                        StepperSettingRow(
                            title = "Ημέρες πριν την έναρξη",
                            subtitle = "Πόσες ημέρες νωρίτερα να έρχεται η ειδοποίηση",
                            valueText = "${settings.reminderDaysBefore} ημ.",
                            onDecrease = {
                                if (settings.reminderDaysBefore > 1) {
                                    onUpdateSettings(
                                        settings.copy(reminderDaysBefore = settings.reminderDaysBefore - 1)
                                    )
                                }
                            },
                            onIncrease = {
                                if (settings.reminderDaysBefore < 7) {
                                    onUpdateSettings(
                                        settings.copy(reminderDaysBefore = settings.reminderDaysBefore + 1)
                                    )
                                }
                            }
                        )

                        HorizontalDivider()

                        val hourLabel = "${settings.reminderHour.toString().padStart(2, '0')}:00"
                        StepperSettingRow(
                            title = "Ώρα ειδοποίησης",
                            subtitle = "Επιθυμητή ώρα αποστολής της υπενθύμισης",
                            valueText = hourLabel,
                            onDecrease = {
                                if (settings.reminderHour > 6) {
                                    onUpdateSettings(
                                        settings.copy(reminderHour = settings.reminderHour - 1)
                                    )
                                }
                            },
                            onIncrease = {
                                if (settings.reminderHour < 22) {
                                    onUpdateSettings(
                                        settings.copy(reminderHour = settings.reminderHour + 1)
                                    )
                                }
                            }
                        )

                        val nextPlan = PeriodReminderScheduler.calculateNextReminderPlan(
                            summary = summary,
                            settings = settings,
                            lastNotifiedPredictedStartIso = null
                        )
                        val scheduleText = if (nextPlan != null) {
                            val d = GreekDateFormatter.formatShortDate(nextPlan.triggerDateTime.toLocalDate())
                            val h = "${nextPlan.triggerDateTime.hour.toString().padStart(2, '0')}:00"
                            "Επόμενη υπενθύμιση: $d στις $h"
                        } else {
                            "Καταχωρήστε μία περίοδο για να προγραμματιστεί υπενθύμιση."
                        }
                        Text(
                            text = scheduleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedButton(
                            onClick = {
                                if (PeriodReminderScheduler.hasNotificationPermission(context)) {
                                    val sent = PeriodReminderScheduler.showReminderNotification(
                                        context = context,
                                        predictedStart = summary.nextPredictedStart,
                                        isTest = true
                                    )
                                    if (sent) {
                                        onShowMessage("Στάλθηκε δοκιμαστική ειδοποίηση")
                                    }
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingTestNotification = true
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Δοκιμαστική ειδοποίηση")
                        }
                    }
                }
            }
        }

        item {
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
                        text = "Δεδομένα & Εξαγωγή",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedButton(
                        onClick = {
                            val exportText = GreekDateFormatter.buildExportSummary(periods, summary)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Ιστορικό Περιόδου")
                                putExtra(Intent.EXTRA_TEXT, exportText)
                            }
                            context.startActivity(
                                Intent.createChooser(sendIntent, "Κοινοποίηση ιστορικού")
                            )
                        },
                        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Εξαγωγή / Κοινοποίηση ιστορικού")
                    }

                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Διαγραφή όλων των δεδομένων",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        item {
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
                        text = "Ιδιωτικότητα & Ιατρική Σημείωση",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• Όλα τα δεδομένα σας αποθηκεύονται τοπικά μόνο στη συσκευή σας και δεν αποστέλλονται σε εξωτερικούς διακομιστές.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Οι προβλέψεις κύκλου και γόνιμων ημερών αποτελούν στατιστικές εκτιμήσεις και δεν υποκαθιστούν ιατρική συμβουλή ή αντισύλληψη.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(64.dp))
        }
    }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Διαγραφή όλων των δεδομένων;") },
            text = {
                Text("Θα διαγραφούν οριστικά όλες οι καταχωρημένες περίοδοι και οι ημερήσιες σημειώσεις σας.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllData()
                    }
                ) {
                    Text("Διαγραφή", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Άκυρο")
                }
            }
        )
    }

    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            title = { Text("Απαιτείται άδεια ειδοποιήσεων") },
            text = {
                Text("Για να λαμβάνετε υπενθυμίσεις πριν την επόμενη περίοδο, επιτρέψτε τις ειδοποιήσεις από τις ρυθμίσεις της εφαρμογής.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionDeniedDialog = false
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        context.startActivity(intent)
                    }
                ) {
                    Text("Ρυθμίσεις")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDeniedDialog = false }) {
                    Text("Κλείσιμο")
                }
            }
        )
    }
}

@Composable
private fun StepperSettingRow(
    title: String,
    subtitle: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalIconButton(onClick = onDecrease) {
                Icon(Icons.Outlined.Remove, contentDescription = "Μείωση: $title")
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FilledTonalIconButton(onClick = onIncrease) {
                Icon(Icons.Outlined.Add, contentDescription = "Αύξηση: $title")
            }
        }
    }
}

@Preview(name = "Settings Screen", showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    val settings = CycleSettings()
    PeriodTrackerTheme {
        SettingsScreen(
            settings = settings,
            periods = emptyList(),
            summary = CycleCalculator.calculateSummary(emptyList(), settings),
            onUpdateSettings = {},
            onClearAllData = {}
        )
    }
}
