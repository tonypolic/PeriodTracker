package com.example.periodtracker.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.repository.LocalPeriodRepository
import com.example.periodtracker.data.repository.PeriodRepository
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class MainTab(val labelGr: String) {
    TODAY("Σήμερα"),
    CALENDAR("Ημερολόγιο"),
    HISTORY("Ιστορικό"),
    SETTINGS("Ρυθμίσεις")
}

data class PeriodTrackerUiState(
    val selectedTab: MainTab = MainTab.TODAY,
    val today: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val selectedCalendarDate: LocalDate? = null,
    val periods: List<PeriodEntry> = emptyList(),
    val dailyLogs: Map<LocalDate, DailyLog> = emptyMap(),
    val settings: CycleSettings = CycleSettings(),
    val summary: CycleSummary = CycleCalculator.calculateSummary(emptyList(), CycleSettings()),
    val editingPeriod: PeriodEntry? = null,
    val isCreatingPeriod: Boolean = false,
    val prefilledStartDate: LocalDate = LocalDate.now()
)

class PeriodTrackerViewModel(
    private val repository: PeriodRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(MainTab.TODAY)
    private val visibleMonth = MutableStateFlow(YearMonth.now())
    private val selectedCalendarDate = MutableStateFlow<LocalDate?>(null)
    private val editingPeriod = MutableStateFlow<PeriodEntry?>(null)
    private val isCreatingPeriod = MutableStateFlow(false)
    private val prefilledStartDate = MutableStateFlow(LocalDate.now())

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private data class NavigationState(
        val selectedTab: MainTab,
        val visibleMonth: YearMonth,
        val selectedCalendarDate: LocalDate?,
        val editingPeriod: PeriodEntry?,
        val isCreatingPeriod: Boolean,
        val prefilledStartDate: LocalDate
    )

    private val navFlow = combine(
        selectedTab,
        visibleMonth,
        selectedCalendarDate,
        editingPeriod,
        isCreatingPeriod,
        prefilledStartDate
    ) { values ->
        NavigationState(
            selectedTab = values[0] as MainTab,
            visibleMonth = values[1] as YearMonth,
            selectedCalendarDate = values[2] as LocalDate?,
            editingPeriod = values[3] as PeriodEntry?,
            isCreatingPeriod = values[4] as Boolean,
            prefilledStartDate = values[5] as LocalDate
        )
    }

    val uiState: StateFlow<PeriodTrackerUiState> = combine(
        repository.periods,
        repository.dailyLogs,
        repository.settings,
        navFlow
    ) { periods, dailyLogs, settings, nav ->
        val today = LocalDate.now()
        PeriodTrackerUiState(
            selectedTab = nav.selectedTab,
            today = today,
            visibleMonth = nav.visibleMonth,
            selectedCalendarDate = nav.selectedCalendarDate,
            periods = periods,
            dailyLogs = dailyLogs,
            settings = settings,
            summary = CycleCalculator.calculateSummary(periods, settings, today),
            editingPeriod = nav.editingPeriod,
            isCreatingPeriod = nav.isCreatingPeriod,
            prefilledStartDate = nav.prefilledStartDate
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PeriodTrackerUiState()
    )

    fun selectTab(tab: MainTab) {
        selectedTab.value = tab
    }

    fun previousMonth() {
        visibleMonth.value = visibleMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        visibleMonth.value = visibleMonth.value.plusMonths(1)
    }

    fun goToCurrentMonth() {
        visibleMonth.value = YearMonth.now()
    }

    fun selectCalendarDate(date: LocalDate) {
        selectedCalendarDate.value = date
    }

    fun dismissCalendarDate() {
        selectedCalendarDate.value = null
    }

    fun openNewPeriodSheet(startDate: LocalDate = LocalDate.now()) {
        editingPeriod.value = null
        prefilledStartDate.value = startDate
        isCreatingPeriod.value = true
    }

    fun openEditPeriodSheet(entry: PeriodEntry) {
        editingPeriod.value = entry
        isCreatingPeriod.value = false
    }

    fun dismissPeriodSheet() {
        editingPeriod.value = null
        isCreatingPeriod.value = false
    }

    fun savePeriod(entry: PeriodEntry) {
        viewModelScope.launch {
            repository.upsertPeriod(entry)
            dismissPeriodSheet()
            _messages.emit(
                if (entry.id == 0L) "Η περίοδος καταχωρήθηκε" else "Η καταχώρηση ενημερώθηκε"
            )
        }
    }

    fun deletePeriod(id: Long) {
        viewModelScope.launch {
            repository.deletePeriod(id)
            dismissPeriodSheet()
            _messages.emit("Η καταχώρηση διαγράφηκε")
        }
    }

    fun quickStartPeriod(date: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            repository.startPeriodOn(date)
            _messages.emit("Καταχωρήθηκε έναρξη περιόδου")
        }
    }

    fun quickEndPeriod(date: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            repository.endActivePeriodOn(date)
            _messages.emit("Καταχωρήθηκε λήξη περιόδου")
        }
    }

    fun saveDailyLog(log: DailyLog) {
        viewModelScope.launch {
            repository.upsertDailyLog(log)
            _messages.emit("Τα στοιχεία ημέρας αποθηκεύτηκαν")
        }
    }

    fun updateSettings(settings: CycleSettings) {
        viewModelScope.launch {
            repository.updateSettings(settings)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _messages.emit("Όλα τα δεδομένα διαγράφηκαν")
        }
    }

    fun showMessage(message: String) {
        viewModelScope.launch {
            _messages.emit(message)
        }
    }
}

class PeriodTrackerViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PeriodTrackerViewModel::class.java)) {
            return PeriodTrackerViewModel(LocalPeriodRepository.getInstance(context)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
