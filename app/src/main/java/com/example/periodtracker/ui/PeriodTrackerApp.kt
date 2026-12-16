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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.ui.components.DayDetailsSheet
import com.example.periodtracker.ui.components.PeriodEntrySheet
import com.example.periodtracker.ui.screens.CalendarScreen
import com.example.periodtracker.ui.screens.HistoryScreen
import com.example.periodtracker.ui.screens.SettingsScreen
import com.example.periodtracker.ui.screens.TodayScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodTrackerApp(
    viewModel: PeriodTrackerViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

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
            if (uiState.selectedTab != MainTab.SETTINGS) {
                FloatingActionButton(
                    onClick = { viewModel.openNewPeriodSheet(uiState.today) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Νέα καταχώρηση περιόδου"
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    val selected = uiState.selectedTab == tab
                    val icon = when (tab) {
                        MainTab.TODAY -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
                        MainTab.CALENDAR -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
                        MainTab.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
                        MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.labelGr) },
                        label = { Text(tab.labelGr) }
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
                onQuickStartPeriod = { viewModel.quickStartPeriod(uiState.today) },
                onQuickEndPeriod = { viewModel.quickEndPeriod(uiState.today) },
                onNewPeriodClick = { viewModel.openNewPeriodSheet(uiState.today) },
                onEditPeriodClick = { viewModel.openEditPeriodSheet(it) },
                onOpenTodayDetails = { viewModel.selectCalendarDate(uiState.today) },
                modifier = contentModifier
            )

            MainTab.CALENDAR -> CalendarScreen(
                visibleMonth = uiState.visibleMonth,
                today = uiState.today,
                periods = uiState.periods,
                dailyLogs = uiState.dailyLogs,
                summary = uiState.summary,
                settings = uiState.settings,
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onGoToToday = viewModel::goToCurrentMonth,
                onDayClick = viewModel::selectCalendarDate,
                modifier = contentModifier
            )

            MainTab.HISTORY -> HistoryScreen(
                today = uiState.today,
                periods = uiState.periods,
                summary = uiState.summary,
                onAddPeriodClick = { viewModel.openNewPeriodSheet(uiState.today) },
                onEditPeriodClick = { viewModel.openEditPeriodSheet(it) },
                modifier = contentModifier
            )

            MainTab.SETTINGS -> SettingsScreen(
                settings = uiState.settings,
                periods = uiState.periods,
                summary = uiState.summary,
                onUpdateSettings = viewModel::updateSettings,
                onClearAllData = viewModel::clearAllData,
                onShowMessage = viewModel::showMessage,
                modifier = contentModifier
            )
        }
    }

    // Period Add / Edit Sheet
    val editingEntry = uiState.editingPeriod
    if (uiState.isCreatingPeriod || editingEntry != null) {
        PeriodEntrySheet(
            existingEntry = editingEntry,
            defaultStartDate = uiState.prefilledStartDate,
            defaultPeriodLengthDays = uiState.settings.defaultPeriodLengthDays,
            onDismiss = viewModel::dismissPeriodSheet,
            onSave = viewModel::savePeriod,
            onDelete = viewModel::deletePeriod
        )
    }

    // Calendar Day Details Sheet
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
            onDismiss = viewModel::dismissCalendarDate,
            onQuickStartPeriod = viewModel::quickStartPeriod,
            onQuickEndPeriod = viewModel::quickEndPeriod,
            onEditPeriod = viewModel::openEditPeriodSheet,
            onOpenNewPeriodForDate = viewModel::openNewPeriodSheet,
            onSaveDailyLog = viewModel::saveDailyLog
        )
    }
}
