package com.example.periodtracker.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.periodtracker.data.backup.BackupDecryptionException
import com.example.periodtracker.data.backup.BackupFormatException
import com.example.periodtracker.data.backup.BackupParseResult
import com.example.periodtracker.data.backup.EncryptedBackupEnvelope
import com.example.periodtracker.data.backup.PeriodBackupManager
import com.example.periodtracker.data.backup.PeriodTrackerBackup
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.repository.LocalPeriodRepository
import com.example.periodtracker.data.repository.PeriodRepository
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

enum class MainTab(val labelGr: String) {
    TODAY("Σήμερα"),
    CALENDAR("Ημερολόγιο"),
    HISTORY("Ιστορικό"),
    SETTINGS("Ρυθμίσεις")
}

data class BackupImportState(
    val pendingEncryptedEnvelope: EncryptedBackupEnvelope? = null,
    val pendingRestoreBackup: PeriodTrackerBackup? = null,
    val importPasswordError: String? = null,
    val isDecrypting: Boolean = false
)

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
    val prefilledStartDate: LocalDate = LocalDate.now(),
    val backupImportState: BackupImportState = BackupImportState()
)

class PeriodTrackerViewModel(
    private val repository: PeriodRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(MainTab.TODAY)
    private val currentDate = MutableStateFlow(LocalDate.now())
    private val visibleMonth = MutableStateFlow(YearMonth.now())
    private val selectedCalendarDate = MutableStateFlow<LocalDate?>(null)
    private val editingPeriod = MutableStateFlow<PeriodEntry?>(null)
    private val isCreatingPeriod = MutableStateFlow(false)
    private val prefilledStartDate = MutableStateFlow(LocalDate.now())
    private val backupImportState = MutableStateFlow(BackupImportState())

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private data class NavigationState(
        val selectedTab: MainTab,
        val today: LocalDate,
        val visibleMonth: YearMonth,
        val selectedCalendarDate: LocalDate?,
        val editingPeriod: PeriodEntry?,
        val isCreatingPeriod: Boolean,
        val prefilledStartDate: LocalDate,
        val backupImportState: BackupImportState
    )

    private val navFlow = combine(
        selectedTab,
        currentDate,
        visibleMonth,
        selectedCalendarDate,
        editingPeriod,
        isCreatingPeriod,
        prefilledStartDate,
        backupImportState
    ) { values ->
        NavigationState(
            selectedTab = values[0] as MainTab,
            today = values[1] as LocalDate,
            visibleMonth = values[2] as YearMonth,
            selectedCalendarDate = values[3] as LocalDate?,
            editingPeriod = values[4] as PeriodEntry?,
            isCreatingPeriod = values[5] as Boolean,
            prefilledStartDate = values[6] as LocalDate,
            backupImportState = values[7] as BackupImportState
        )
    }

    val uiState: StateFlow<PeriodTrackerUiState> = combine(
        repository.periods,
        repository.dailyLogs,
        repository.settings,
        navFlow
    ) { periods, dailyLogs, settings, nav ->
        PeriodTrackerUiState(
            selectedTab = nav.selectedTab,
            today = nav.today,
            visibleMonth = nav.visibleMonth,
            selectedCalendarDate = nav.selectedCalendarDate,
            periods = periods,
            dailyLogs = dailyLogs,
            settings = settings,
            summary = CycleCalculator.calculateSummary(periods, settings, nav.today),
            editingPeriod = nav.editingPeriod,
            isCreatingPeriod = nav.isCreatingPeriod,
            prefilledStartDate = nav.prefilledStartDate,
            backupImportState = nav.backupImportState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PeriodTrackerUiState()
    )

    fun refreshCurrentDate() {
        val actualToday = LocalDate.now()
        if (currentDate.value != actualToday) {
            val previousTodayMonth = YearMonth.from(currentDate.value)
            currentDate.value = actualToday
            if (visibleMonth.value == previousTodayMonth) {
                visibleMonth.value = YearMonth.from(actualToday)
            }
        }
    }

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
        visibleMonth.value = YearMonth.from(currentDate.value)
    }

    fun selectCalendarDate(date: LocalDate) {
        selectedCalendarDate.value = date
    }

    fun dismissCalendarDate() {
        selectedCalendarDate.value = null
    }

    fun openNewPeriodSheet(startDate: LocalDate = currentDate.value) {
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

    fun quickStartPeriod(date: LocalDate = currentDate.value) {
        viewModelScope.launch {
            repository.startPeriodOn(date)
            _messages.emit("Καταχωρήθηκε έναρξη περιόδου")
        }
    }

    fun quickEndPeriod(date: LocalDate = currentDate.value) {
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

    fun prepareParsedBackup(rawText: String) {
        viewModelScope.launch {
            try {
                when (val result = withContext(Dispatchers.Default) { PeriodBackupManager.parseBackup(rawText) }) {
                    is BackupParseResult.Plain -> {
                        backupImportState.value = BackupImportState(pendingRestoreBackup = result.backup)
                    }
                    is BackupParseResult.Encrypted -> {
                        backupImportState.value = BackupImportState(pendingEncryptedEnvelope = result.envelope)
                    }
                }
            } catch (e: BackupFormatException) {
                _messages.emit(e.message ?: "Μη έγκυρο αρχείο αντιγράφου ασφαλείας")
            } catch (e: Exception) {
                _messages.emit(e.message ?: "Αποτυχία ανάγνωσης αρχείου")
            }
        }
    }

    fun decryptPendingBackup(password: String) {
        val envelope = backupImportState.value.pendingEncryptedEnvelope ?: return
        viewModelScope.launch {
            backupImportState.value = backupImportState.value.copy(
                isDecrypting = true,
                importPasswordError = null
            )
            try {
                val backup = withContext(Dispatchers.Default) {
                    PeriodBackupManager.decryptBackup(envelope, password)
                }
                backupImportState.value = BackupImportState(pendingRestoreBackup = backup)
            } catch (e: BackupDecryptionException) {
                backupImportState.value = backupImportState.value.copy(
                    isDecrypting = false,
                    importPasswordError = e.message
                )
            } catch (e: BackupFormatException) {
                backupImportState.value = backupImportState.value.copy(
                    isDecrypting = false,
                    importPasswordError = e.message
                )
            }
        }
    }

    fun clearImportPasswordError() {
        if (backupImportState.value.importPasswordError != null) {
            backupImportState.value = backupImportState.value.copy(importPasswordError = null)
        }
    }

    fun dismissBackupImport() {
        if (!backupImportState.value.isDecrypting) {
            backupImportState.value = BackupImportState()
        }
    }

    fun confirmRestoreBackup(replaceExisting: Boolean) {
        val backup = backupImportState.value.pendingRestoreBackup ?: return
        backupImportState.value = BackupImportState()
        restoreBackup(backup, replaceExisting)
    }

    fun restoreBackup(backup: PeriodTrackerBackup, replaceExisting: Boolean) {
        viewModelScope.launch {
            val stats = repository.restoreBackup(backup, replaceExisting)
            val actionLabel = if (stats.replacedExisting) "Επαναφέρθηκαν" else "Συγχωνεύτηκαν"
            _messages.emit(
                "$actionLabel ${stats.periodsCount} περίοδοι και ${stats.dailyLogsCount} σημειώσεις"
            )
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
