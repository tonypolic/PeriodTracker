package com.example.periodtracker.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.window.core.layout.WindowSizeClass
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.ui.components.DayDetailsSheet
import com.example.periodtracker.ui.components.PeriodEntrySheet
import com.example.periodtracker.ui.screens.CalendarScreen
import com.example.periodtracker.ui.screens.HistoryScreen
import com.example.periodtracker.ui.screens.SettingsScreen
import com.example.periodtracker.ui.screens.TodayScreen
import com.example.periodtracker.ui.theme.PeriodTrackerTheme
import java.time.LocalDate

@Composable
fun PeriodTrackerApp(
    viewModel: PeriodTrackerViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentDate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    PeriodTrackerShell(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSelectTab = viewModel::selectTab,
        onQuickStartPeriod = viewModel::quickStartPeriod,
        onQuickEndPeriod = viewModel::quickEndPeriod,
        onOpenNewPeriodSheet = viewModel::openNewPeriodSheet,
        onOpenEditPeriodSheet = viewModel::openEditPeriodSheet,
        onDismissPeriodSheet = viewModel::dismissPeriodSheet,
        onSavePeriod = viewModel::savePeriod,
        onDeletePeriod = viewModel::deletePeriod,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onGoToCurrentMonth = viewModel::goToCurrentMonth,
        onSelectCalendarDate = viewModel::selectCalendarDate,
        onDismissCalendarDate = viewModel::dismissCalendarDate,
        onSaveDailyLog = viewModel::saveDailyLog,
        onUpdateSettings = viewModel::updateSettings,
        onPrepareBackupImport = viewModel::prepareParsedBackup,
        onDecryptPendingBackup = viewModel::decryptPendingBackup,
        onClearImportPasswordError = viewModel::clearImportPasswordError,
        onDismissBackupImport = viewModel::dismissBackupImport,
        onConfirmRestoreBackup = viewModel::confirmRestoreBackup,
        onClearAllData = viewModel::clearAllData,
        onShowMessage = viewModel::showMessage
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodTrackerShell(
    uiState: PeriodTrackerUiState,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (MainTab) -> Unit,
    onQuickStartPeriod: (LocalDate) -> Unit,
    onQuickEndPeriod: (LocalDate) -> Unit,
    onOpenNewPeriodSheet: (LocalDate) -> Unit,
    onOpenEditPeriodSheet: (PeriodEntry) -> Unit,
    onDismissPeriodSheet: () -> Unit,
    onSavePeriod: (PeriodEntry) -> Unit,
    onDeletePeriod: (Long) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToCurrentMonth: () -> Unit,
    onSelectCalendarDate: (LocalDate) -> Unit,
    onDismissCalendarDate: () -> Unit,
    onSaveDailyLog: (DailyLog) -> Unit,
    onUpdateSettings: (CycleSettings) -> Unit,
    onPrepareBackupImport: (String) -> Unit,
    onDecryptPendingBackup: (String) -> Unit,
    onClearImportPasswordError: () -> Unit,
    onDismissBackupImport: () -> Unit,
    onConfirmRestoreBackup: (Boolean) -> Unit,
    onClearAllData: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val useNavigationRail = !adaptiveInfo.windowPosture.isTabletop &&
        adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

    val navigationSuiteType = if (useNavigationRail) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteType.NavigationBar
    }

    val hasActiveOverlay = uiState.isCreatingPeriod ||
        uiState.editingPeriod != null ||
        uiState.selectedCalendarDate != null ||
        uiState.backupImportState.pendingEncryptedEnvelope != null ||
        uiState.backupImportState.pendingRestoreBackup != null

    NavigationSuiteScaffold(
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (hasActiveOverlay || event.type != KeyEventType.KeyDown) {
                return@onPreviewKeyEvent false
            }
            when {
                event.isCtrlPressed && event.key == Key.One -> {
                    onSelectTab(MainTab.TODAY); true
                }
                event.isCtrlPressed && event.key == Key.Two -> {
                    onSelectTab(MainTab.CALENDAR); true
                }
                event.isCtrlPressed && event.key == Key.Three -> {
                    onSelectTab(MainTab.HISTORY); true
                }
                event.isCtrlPressed && event.key == Key.Four -> {
                    onSelectTab(MainTab.SETTINGS); true
                }
                event.isCtrlPressed && event.key == Key.N -> {
                    onOpenNewPeriodSheet(uiState.today); true
                }
                uiState.selectedTab == MainTab.CALENDAR && event.isAltPressed && event.key == Key.DirectionLeft -> {
                    onPreviousMonth(); true
                }
                uiState.selectedTab == MainTab.CALENDAR && event.isAltPressed && event.key == Key.DirectionRight -> {
                    onNextMonth(); true
                }
                else -> false
            }
        },
        navigationSuiteType = navigationSuiteType,
        navigationItems = {
            MainTab.entries.forEach { tab ->
                val selected = uiState.selectedTab == tab
                val icon = when (tab) {
                    MainTab.TODAY -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
                    MainTab.CALENDAR -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
                    MainTab.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
                    MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
                }
                NavigationSuiteItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(icon, contentDescription = tab.labelGr) },
                    label = { Text(tab.labelGr) }
                )
            }
        },
        primaryActionContent = {
            if (useNavigationRail && uiState.selectedTab != MainTab.SETTINGS) {
                FloatingActionButton(
                    onClick = { onOpenNewPeriodSheet(uiState.today) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Νέα καταχώρηση περιόδου"
                    )
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (uiState.selectedTab) {
                                MainTab.TODAY -> "Κύκλος"
                                MainTab.CALENDAR -> "Ημερολόγιο"
                                MainTab.HISTORY -> "Ιστορικό"
                                MainTab.SETTINGS -> "Ρυθμίσεις"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (!useNavigationRail && uiState.selectedTab != MainTab.SETTINGS) {
                    FloatingActionButton(
                        onClick = { onOpenNewPeriodSheet(uiState.today) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Νέα καταχώρηση περιόδου"
                        )
                    }
                }
            }
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)

            when (uiState.selectedTab) {
                MainTab.TODAY -> TodayScreen(
                    today = uiState.today,
                    summary = uiState.summary,
                    settings = uiState.settings,
                    todayLog = uiState.dailyLogs[uiState.today],
                    onQuickStartPeriod = { onQuickStartPeriod(uiState.today) },
                    onQuickEndPeriod = { onQuickEndPeriod(uiState.today) },
                    onNewPeriodClick = { onOpenNewPeriodSheet(uiState.today) },
                    onEditPeriodClick = onOpenEditPeriodSheet,
                    onOpenTodayDetails = { onSelectCalendarDate(uiState.today) },
                    modifier = contentModifier
                )

                MainTab.CALENDAR -> CalendarScreen(
                    visibleMonth = uiState.visibleMonth,
                    today = uiState.today,
                    periods = uiState.periods,
                    dailyLogs = uiState.dailyLogs,
                    summary = uiState.summary,
                    settings = uiState.settings,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onGoToToday = onGoToCurrentMonth,
                    onDayClick = onSelectCalendarDate,
                    modifier = contentModifier
                )

                MainTab.HISTORY -> HistoryScreen(
                    today = uiState.today,
                    periods = uiState.periods,
                    summary = uiState.summary,
                    onAddPeriodClick = { onOpenNewPeriodSheet(uiState.today) },
                    onEditPeriodClick = onOpenEditPeriodSheet,
                    modifier = contentModifier
                )

                MainTab.SETTINGS -> SettingsScreen(
                    settings = uiState.settings,
                    periods = uiState.periods,
                    dailyLogs = uiState.dailyLogs,
                    summary = uiState.summary,
                    today = uiState.today,
                    backupImportState = uiState.backupImportState,
                    onUpdateSettings = onUpdateSettings,
                    onPrepareBackupImport = onPrepareBackupImport,
                    onDecryptPendingBackup = onDecryptPendingBackup,
                    onClearImportPasswordError = onClearImportPasswordError,
                    onDismissBackupImport = onDismissBackupImport,
                    onConfirmRestoreBackup = onConfirmRestoreBackup,
                    onClearAllData = onClearAllData,
                    onShowMessage = onShowMessage,
                    modifier = contentModifier
                )
            }
        }
    }

    val editingEntry = uiState.editingPeriod
    if (uiState.isCreatingPeriod || editingEntry != null) {
        PeriodEntrySheet(
            existingEntry = editingEntry,
            defaultStartDate = uiState.prefilledStartDate,
            defaultPeriodLengthDays = uiState.settings.defaultPeriodLengthDays,
            onDismiss = onDismissPeriodSheet,
            onSave = onSavePeriod,
            onDelete = onDeletePeriod
        )
    }

    val selectedDate = uiState.selectedCalendarDate
    if (selectedDate != null) {
        val periodOnDate = CycleCalculator.findPeriodForDate(
            date = selectedDate,
            periods = uiState.periods,
            today = uiState.today
        )
        val isPredicted = periodOnDate == null &&
            CycleCalculator.isDateInPredictedPeriod(selectedDate, uiState.summary)
        val isFertile = periodOnDate == null &&
            CycleCalculator.isDateInFertileWindow(selectedDate, uiState.summary, uiState.settings)

        DayDetailsSheet(
            date = selectedDate,
            periodOnDate = periodOnDate,
            activePeriod = uiState.summary.activePeriod,
            isPredictedPeriod = isPredicted,
            isFertileDay = isFertile,
            existingDailyLog = uiState.dailyLogs[selectedDate],
            onDismiss = onDismissCalendarDate,
            onQuickStartPeriod = onQuickStartPeriod,
            onQuickEndPeriod = onQuickEndPeriod,
            onEditPeriod = onOpenEditPeriodSheet,
            onOpenNewPeriodForDate = onOpenNewPeriodSheet,
            onSaveDailyLog = onSaveDailyLog
        )
    }
}

@Preview(name = "App Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "App Foldable", device = Devices.FOLDABLE, showBackground = true)
@Preview(name = "App Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "App Desktop", device = Devices.DESKTOP, showBackground = true)
@Composable
private fun PeriodTrackerShellPreview() {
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
    val uiState = PeriodTrackerUiState(
        selectedTab = MainTab.TODAY,
        today = today,
        periods = periods,
        dailyLogs = mapOf(today to DailyLog(today, symptoms = setOf(Symptom.BLOATING), mood = Mood.HAPPY)),
        settings = settings,
        summary = CycleCalculator.calculateSummary(periods, settings, today)
    )
    PeriodTrackerTheme {
        PeriodTrackerShell(
            uiState = uiState,
            snackbarHostState = remember { SnackbarHostState() },
            onSelectTab = {},
            onQuickStartPeriod = {},
            onQuickEndPeriod = {},
            onOpenNewPeriodSheet = {},
            onOpenEditPeriodSheet = {},
            onDismissPeriodSheet = {},
            onSavePeriod = {},
            onDeletePeriod = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onGoToCurrentMonth = {},
            onSelectCalendarDate = {},
            onDismissCalendarDate = {},
            onSaveDailyLog = {},
            onUpdateSettings = {},
            onPrepareBackupImport = {},
            onDecryptPendingBackup = {},
            onClearImportPasswordError = {},
            onDismissBackupImport = {},
            onConfirmRestoreBackup = {},
            onClearAllData = {},
            onShowMessage = {}
        )
    }
}
