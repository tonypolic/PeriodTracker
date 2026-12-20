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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.periodtracker.data.backup.ExportImportHelper
import com.example.periodtracker.data.backup.PeriodBackupManager
import com.example.periodtracker.data.backup.PeriodReportExporter
import com.example.periodtracker.data.backup.ReportRange
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import com.example.periodtracker.notifications.PeriodReminderScheduler
import com.example.periodtracker.ui.BackupImportState
import com.example.periodtracker.ui.components.WindowLayoutMode
import com.example.periodtracker.ui.components.rememberWindowLayoutMode
import com.example.periodtracker.ui.theme.PeriodTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(
    settings: CycleSettings,
    periods: List<PeriodEntry>,
    dailyLogs: Map<LocalDate, DailyLog>,
    summary: CycleSummary,
    today: LocalDate,
    backupImportState: BackupImportState,
    onUpdateSettings: (CycleSettings) -> Unit,
    onPrepareBackupImport: (String) -> Unit,
    onDecryptPendingBackup: (String) -> Unit,
    onClearImportPasswordError: () -> Unit,
    onDismissBackupImport: () -> Unit,
    onConfirmRestoreBackup: (Boolean) -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layoutMode = rememberWindowLayoutMode()

    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingTestNotification by rememberSaveable { mutableStateOf(false) }
    var showPermissionDeniedDialog by rememberSaveable { mutableStateOf(false) }

    // Backup export dialog state
    var showExportBackupDialog by rememberSaveable { mutableStateOf(false) }
    var exportUseEncryption by rememberSaveable { mutableStateOf(true) }
    var exportPassword by rememberSaveable { mutableStateOf("") }
    var exportConfirmPassword by rememberSaveable { mutableStateOf("") }
    var exportPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var pendingExportEncrypted by rememberSaveable { mutableStateOf(false) }
    var pendingExportPassword by rememberSaveable { mutableStateOf("") }
    var selectedReportRange by rememberSaveable { mutableStateOf(ReportRange.ALL) }

    // Backup import password field state (envelope/backup live in ViewModel)
    var importPassword by rememberSaveable { mutableStateOf("") }
    var importPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var isProcessingIo by rememberSaveable { mutableStateOf(false) }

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

    // SAF: Save JSON Backup
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val encrypted = pendingExportEncrypted
        val password = pendingExportPassword
        pendingExportPassword = ""
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingIo = true
            try {
                val json = withContext(Dispatchers.Default) {
                    if (encrypted) {
                        PeriodBackupManager.exportEncryptedJson(periods, dailyLogs, settings, password)
                    } else {
                        PeriodBackupManager.exportPlainJson(periods, dailyLogs, settings)
                    }
                }
                ExportImportHelper.writeTextToUri(context, uri, json)
                onShowMessage(
                    if (encrypted) "Το κρυπτογραφημένο backup αποθηκεύτηκε"
                    else "Το αντίγραφο ασφαλείας αποθηκεύτηκε"
                )
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία αποθήκευσης αντιγράφου ασφαλείας")
            } finally {
                isProcessingIo = false
            }
        }
    }

    // SAF: Open JSON Backup
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingIo = true
            try {
                val rawText = ExportImportHelper.readTextFromUri(context, uri)
                importPassword = ""
                onPrepareBackupImport(rawText)
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία ανάγνωσης αρχείου")
            } finally {
                isProcessingIo = false
            }
        }
    }

    // SAF: Save PDF Report
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val range = selectedReportRange
        scope.launch {
            isProcessingIo = true
            try {
                ExportImportHelper.writePdfToUri(
                    context = context,
                    uri = uri,
                    periods = periods,
                    dailyLogs = dailyLogs,
                    summary = summary,
                    settings = settings,
                    range = range,
                    generatedAt = today
                )
                onShowMessage("Η αναφορά PDF αποθηκεύτηκε")
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία δημιουργίας PDF")
            } finally {
                isProcessingIo = false
            }
        }
    }

    // SAF: Save CSV Report
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val range = selectedReportRange
        scope.launch {
            isProcessingIo = true
            try {
                val csv = withContext(Dispatchers.Default) {
                    PeriodReportExporter.buildCsvReport(periods, dailyLogs, today, range)
                }
                ExportImportHelper.writeTextToUri(context, uri, csv)
                onShowMessage("Το αρχείο CSV αποθηκεύτηκε")
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία εξαγωγής CSV")
            } finally {
                isProcessingIo = false
            }
        }
    }

    val onToggleReminder: (Boolean) -> Unit = { enabled ->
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

    val onSendTestNotification: () -> Unit = {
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
    }

    val onViewPdf: () -> Unit = {
        val range = selectedReportRange
        scope.launch {
            isProcessingIo = true
            try {
                val fileName = "period_tracker_report_$today.pdf"
                val uri = ExportImportHelper.createShareablePdfUri(
                    context = context,
                    fileName = fileName,
                    periods = periods,
                    dailyLogs = dailyLogs,
                    summary = summary,
                    settings = settings,
                    range = range,
                    generatedAt = today
                )
                if (!ExportImportHelper.launchViewPdfIntent(context, uri)) {
                    onShowMessage("Δεν βρέθηκε εφαρμογή προβολής PDF. Χρησιμοποιήστε Αποθήκευση.")
                }
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία δημιουργίας PDF")
            } finally {
                isProcessingIo = false
            }
        }
    }

    val onSharePdf: () -> Unit = {
        val range = selectedReportRange
        scope.launch {
            isProcessingIo = true
            try {
                val fileName = "period_tracker_report_$today.pdf"
                val uri = ExportImportHelper.createShareablePdfUri(
                    context = context,
                    fileName = fileName,
                    periods = periods,
                    dailyLogs = dailyLogs,
                    summary = summary,
                    settings = settings,
                    range = range,
                    generatedAt = today
                )
                if (!ExportImportHelper.launchShareFileIntent(
                        context = context,
                        uri = uri,
                        mimeType = "application/pdf",
                        subject = "Ιατρική Αναφορά Κύκλου ($today)",
                        chooserTitle = "Κοινοποίηση αναφοράς PDF"
                    )
                ) {
                    onShowMessage("Δεν βρέθηκε εφαρμογή κοινοποίησης")
                }
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία κοινοποίησης PDF")
            } finally {
                isProcessingIo = false
            }
        }
    }

    val onShareCsv: () -> Unit = {
        val range = selectedReportRange
        scope.launch {
            isProcessingIo = true
            try {
                val csv = withContext(Dispatchers.Default) {
                    PeriodReportExporter.buildCsvReport(periods, dailyLogs, today, range)
                }
                val fileName = "period_tracker_data_$today.csv"
                val uri = ExportImportHelper.createShareableTextFileUri(context, fileName, csv)
                if (!ExportImportHelper.launchShareFileIntent(
                        context = context,
                        uri = uri,
                        mimeType = "text/csv",
                        subject = "Δεδομένα Κύκλου CSV ($today)",
                        chooserTitle = "Κοινοποίηση αρχείου CSV"
                    )
                ) {
                    onShowMessage("Δεν βρέθηκε εφαρμογή κοινοποίησης")
                }
            } catch (e: Exception) {
                onShowMessage(e.message ?: "Αποτυχία κοινοποίησης CSV")
            } finally {
                isProcessingIo = false
            }
        }
    }

    val onShareTextSummary: () -> Unit = {
        val filteredPeriods = PeriodReportExporter.filterPeriodsForRange(periods, selectedReportRange, today)
        val exportText = GreekDateFormatter.buildExportSummary(
            periods = filteredPeriods,
            summary = summary,
            rangeLabel = selectedReportRange.labelGr
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Ιστορικό Περιόδου")
            putExtra(Intent.EXTRA_TEXT, exportText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Κοινοποίηση ιστορικού"))
        }.onFailure {
            onShowMessage("Δεν βρέθηκε εφαρμογή κοινοποίησης")
        }
    }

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
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    NotificationSettingsCard(
                        settings = settings,
                        summary = summary,
                        onToggleReminder = onToggleReminder,
                        onUpdateSettings = onUpdateSettings,
                        onSendTestNotification = onSendTestNotification
                    )
                    CycleParametersCard(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings
                    )
                    PrivacyInfoCard()
                    Spacer(modifier = Modifier.height(24.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BackupRestoreCard(
                        periodsCount = periods.size,
                        dailyLogsCount = dailyLogs.values.count { !it.isEmpty },
                        isBusy = isProcessingIo,
                        onOpenExportBackup = {
                            exportPassword = ""
                            exportConfirmPassword = ""
                            exportPasswordVisible = false
                            showExportBackupDialog = true
                        },
                        onOpenImportBackup = {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    )
                    ReportsExportCard(
                        selectedRange = selectedReportRange,
                        isBusy = isProcessingIo,
                        onSelectRange = { selectedReportRange = it },
                        onSavePdf = { createPdfLauncher.launch("period_tracker_report_$today.pdf") },
                        onViewPdf = onViewPdf,
                        onSharePdf = onSharePdf,
                        onSaveCsv = { createCsvLauncher.launch("period_tracker_data_$today.csv") },
                        onShareCsv = onShareCsv,
                        onShareTextSummary = onShareTextSummary
                    )
                    DangerZoneCard(onRequestClear = { showClearConfirm = true })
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
                    NotificationSettingsCard(
                        settings = settings,
                        summary = summary,
                        onToggleReminder = onToggleReminder,
                        onUpdateSettings = onUpdateSettings,
                        onSendTestNotification = onSendTestNotification
                    )
                }
                item {
                    CycleParametersCard(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings
                    )
                }
                item {
                    BackupRestoreCard(
                        periodsCount = periods.size,
                        dailyLogsCount = dailyLogs.values.count { !it.isEmpty },
                        isBusy = isProcessingIo,
                        onOpenExportBackup = {
                            exportPassword = ""
                            exportConfirmPassword = ""
                            exportPasswordVisible = false
                            showExportBackupDialog = true
                        },
                        onOpenImportBackup = {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    )
                }
                item {
                    ReportsExportCard(
                        selectedRange = selectedReportRange,
                        isBusy = isProcessingIo,
                        onSelectRange = { selectedReportRange = it },
                        onSavePdf = { createPdfLauncher.launch("period_tracker_report_$today.pdf") },
                        onViewPdf = onViewPdf,
                        onSharePdf = onSharePdf,
                        onSaveCsv = { createCsvLauncher.launch("period_tracker_data_$today.csv") },
                        onShareCsv = onShareCsv,
                        onShareTextSummary = onShareTextSummary
                    )
                }
                item {
                    DangerZoneCard(onRequestClear = { showClearConfirm = true })
                }
                item {
                    PrivacyInfoCard()
                }
                item {
                    Spacer(modifier = Modifier.height(64.dp))
                }
            }
        }
    }

    // Export Backup Dialog (Encrypted AES-256 or Plain JSON)
    if (showExportBackupDialog) {
        val passwordsMatch = exportPassword == exportConfirmPassword
        val passwordValid = !exportUseEncryption || (exportPassword.length >= 4 && passwordsMatch)

        AlertDialog(
            onDismissRequest = { showExportBackupDialog = false },
            title = { Text("Εξαγωγή Backup (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Κρυπτογράφηση AES-256",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (exportUseEncryption) {
                                    "Προστατεύει το αρχείο με κωδικό πρόσβασης"
                                } else {
                                    "Απλό (μη κρυπτογραφημένο) JSON αρχείο"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = exportUseEncryption,
                            onCheckedChange = { exportUseEncryption = it }
                        )
                    }

                    if (exportUseEncryption) {
                        val strengthLabel = when {
                            exportPassword.isEmpty() -> null
                            exportPassword.length < 4 -> "Απαιτούνται τουλάχιστον 4 χαρακτήρες"
                            exportPassword.length < 8 -> "Μέτρια ισχύς κωδικού (προτείνεται 8+)"
                            else -> "Ισχυρός κωδικός AES-256"
                        }
                        OutlinedTextField(
                            value = exportPassword,
                            onValueChange = { exportPassword = it },
                            label = { Text("Κωδικός backup (τουλ. 4 χαρακτ.)") },
                            singleLine = true,
                            supportingText = strengthLabel?.let { label -> { Text(label) } },
                            visualTransformation = if (exportPasswordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { exportPasswordVisible = !exportPasswordVisible }) {
                                    Icon(
                                        imageVector = if (exportPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (exportPasswordVisible) "Απόκρυψη κωδικού" else "Εμφάνιση κωδικού"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = exportConfirmPassword,
                            onValueChange = { exportConfirmPassword = it },
                            label = { Text("Επιβεβαίωση κωδικού") },
                            singleLine = true,
                            isError = exportConfirmPassword.isNotEmpty() && !passwordsMatch,
                            supportingText = if (exportConfirmPassword.isNotEmpty() && !passwordsMatch) {
                                { Text("Οι κωδικοί δεν ταιριάζουν") }
                            } else {
                                null
                            },
                            visualTransformation = if (exportPasswordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = passwordValid,
                        onClick = {
                            val encrypted = exportUseEncryption
                            val pwd = exportPassword
                            showExportBackupDialog = false
                            scope.launch {
                                isProcessingIo = true
                                try {
                                    val json = withContext(Dispatchers.Default) {
                                        if (encrypted) {
                                            PeriodBackupManager.exportEncryptedJson(periods, dailyLogs, settings, pwd)
                                        } else {
                                            PeriodBackupManager.exportPlainJson(periods, dailyLogs, settings)
                                        }
                                    }
                                    val suffix = if (encrypted) "encrypted" else "plain"
                                    val fileName = "period_tracker_backup_${suffix}_$today.json"
                                    val uri = ExportImportHelper.createShareableTextFileUri(context, fileName, json)
                                    if (!ExportImportHelper.launchShareFileIntent(
                                            context = context,
                                            uri = uri,
                                            mimeType = "application/json",
                                            subject = "PeriodTracker Backup ($today)",
                                            chooserTitle = "Κοινοποίηση αντιγράφου ασφαλείας"
                                        )
                                    ) {
                                        onShowMessage("Δεν βρέθηκε εφαρμογή κοινοποίησης")
                                    }
                                } catch (e: Exception) {
                                    onShowMessage(e.message ?: "Αποτυχία κοινοποίησης backup")
                                } finally {
                                    isProcessingIo = false
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Κοινοποίηση")
                    }
                    Button(
                        enabled = passwordValid,
                        onClick = {
                            pendingExportEncrypted = exportUseEncryption
                            pendingExportPassword = exportPassword
                            showExportBackupDialog = false
                            val suffix = if (exportUseEncryption) "encrypted" else "plain"
                            createBackupLauncher.launch("period_tracker_backup_${suffix}_$today.json")
                        }
                    ) {
                        Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Αποθήκευση")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportBackupDialog = false }) {
                    Text("Άκυρο")
                }
            }
        )
    }

    // Encrypted Backup Password Prompt Dialog
    val encryptedEnvelope = backupImportState.pendingEncryptedEnvelope
    if (encryptedEnvelope != null) {
        val isDecrypting = backupImportState.isDecrypting
        AlertDialog(
            onDismissRequest = {
                if (!isDecrypting) {
                    importPassword = ""
                    onDismissBackupImport()
                }
            },
            title = { Text("Κρυπτογραφημένο Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Εισαγάγετε τον κωδικό πρόσβασης για την αποκρυπτογράφηση του αντιγράφου ασφαλείας.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = importPassword,
                        onValueChange = {
                            importPassword = it
                            onClearImportPasswordError()
                        },
                        label = { Text("Κωδικός πρόσβασης") },
                        singleLine = true,
                        isError = backupImportState.importPasswordError != null,
                        supportingText = backupImportState.importPasswordError?.let { err -> { Text(err) } },
                        visualTransformation = if (importPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { importPasswordVisible = !importPasswordVisible }) {
                                Icon(
                                    imageVector = if (importPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (importPasswordVisible) "Απόκρυψη κωδικού" else "Εμφάνιση κωδικού"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isDecrypting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Αποκρυπτογράφηση...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = importPassword.isNotEmpty() && !isDecrypting,
                    onClick = { onDecryptPendingBackup(importPassword) }
                ) {
                    Text("Ξεκλείδωμα")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDecrypting,
                    onClick = {
                        importPassword = ""
                        onDismissBackupImport()
                    }
                ) {
                    Text("Άκυρο")
                }
            }
        )
    }

    // Restore Confirmation Dialog (Merge vs Replace)
    val restoreBackup = backupImportState.pendingRestoreBackup
    if (restoreBackup != null) {
        AlertDialog(
            onDismissRequest = { onDismissBackupImport() },
            title = { Text("Επαναφορά Δεδομένων") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Το αντίγραφο περιέχει:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "• ${restoreBackup.periods.size} καταχωρημένες περιόδους\n" +
                            "• ${restoreBackup.dailyLogs.size} ημερήσιες καταγραφές\n" +
                            "• Κύκλος ${restoreBackup.settings.defaultCycleLengthDays} ημ. / Περίοδος ${restoreBackup.settings.defaultPeriodLengthDays} ημ." +
                            if (restoreBackup.exportedAt.isNotBlank()) "\n• Εξαγωγή: ${restoreBackup.exportedAt.take(16).replace('T', ' ')}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Επιλέξτε «Συγχώνευση» για προσθήκη/ενημέρωση ή «Αντικατάσταση» για πλήρη επαναφορά (μαζί με τις ρυθμίσεις).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onConfirmRestoreBackup(false) }
                    ) {
                        Text("Συγχώνευση")
                    }
                    Button(
                        onClick = { onConfirmRestoreBackup(true) }
                    ) {
                        Text("Αντικατάσταση")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { onDismissBackupImport() }) {
                    Text("Άκυρο")
                }
            }
        )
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
private fun NotificationSettingsCard(
    settings: CycleSettings,
    summary: CycleSummary,
    onToggleReminder: (Boolean) -> Unit,
    onUpdateSettings: (CycleSettings) -> Unit,
    onSendTestNotification: () -> Unit
) {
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
                    onCheckedChange = onToggleReminder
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
                    onClick = onSendTestNotification,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Δοκιμαστική ειδοποίηση")
                }
            }
        }
    }
}

@Composable
private fun CycleParametersCard(
    settings: CycleSettings,
    onUpdateSettings: (CycleSettings) -> Unit
) {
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

@Composable
private fun BackupRestoreCard(
    periodsCount: Int,
    dailyLogsCount: Int,
    isBusy: Boolean,
    onOpenExportBackup: () -> Unit,
    onOpenImportBackup: () -> Unit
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Αντίγραφα Ασφαλείας (JSON)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Δημιουργήστε κρυπτογραφημένο (AES-256) ή απλό JSON αντίγραφο για μεταφορά ή αποκατάσταση ($periodsCount περίοδοι, $dailyLogsCount ημερ. σημειώσεις).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenExportBackup,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Εξαγωγή JSON")
                }
                OutlinedButton(
                    onClick = onOpenImportBackup,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Εισαγωγή")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportsExportCard(
    selectedRange: ReportRange,
    isBusy: Boolean,
    onSelectRange: (ReportRange) -> Unit,
    onSavePdf: () -> Unit,
    onViewPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onShareTextSummary: () -> Unit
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
                text = "Αναφορές Γιατρού & Excel / PC",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Εξαγάγετε αναλυτική αναφορά PDF για τον γυναικολόγο ή αρχείο CSV (UTF-8) συμβατό με Microsoft Excel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReportRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { onSelectRange(range) },
                        label = { Text(range.labelGr) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onSavePdf,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Αποθ. PDF")
                }
                OutlinedButton(
                    onClick = onViewPdf,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Προβολή")
                }
                OutlinedButton(
                    onClick = onSharePdf,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Κοιν.")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onSaveCsv,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.TableChart, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Αποθ. CSV")
                }
                OutlinedButton(
                    onClick = onShareCsv,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Κοιν. CSV")
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = onShareTextSummary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Κοινοποίηση σύνοψης κειμένου")
            }
        }
    }
}

@Composable
private fun DangerZoneCard(onRequestClear: () -> Unit) {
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
            Text(
                text = "Διαχείριση Δεδομένων",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onRequestClear,
                modifier = Modifier.fillMaxWidth()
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

@Composable
private fun PrivacyInfoCard() {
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

@Preview(name = "Settings Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Settings Foldable", device = Devices.FOLDABLE, showBackground = true)
@Preview(name = "Settings Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "Settings Desktop", device = Devices.DESKTOP, showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    val settings = CycleSettings()
    val today = LocalDate.of(2026, 12, 17)
    PeriodTrackerTheme {
        SettingsScreen(
            settings = settings,
            periods = emptyList(),
            dailyLogs = emptyMap(),
            summary = CycleCalculator.calculateSummary(emptyList(), settings, today),
            today = today,
            backupImportState = BackupImportState(),
            onUpdateSettings = {},
            onPrepareBackupImport = {},
            onDecryptPendingBackup = {},
            onClearImportPasswordError = {},
            onDismissBackupImport = {},
            onConfirmRestoreBackup = {},
            onClearAllData = {}
        )
    }
}
