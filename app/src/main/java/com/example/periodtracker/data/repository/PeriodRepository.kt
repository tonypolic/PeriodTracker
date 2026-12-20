package com.example.periodtracker.data.repository

import android.content.Context
import com.example.periodtracker.data.backup.PeriodTrackerBackup
import com.example.periodtracker.data.backup.RestoreStats
import com.example.periodtracker.data.local.PeriodDatabaseHelper
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.notifications.PeriodReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate

interface PeriodRepository {
    val periods: StateFlow<List<PeriodEntry>>
    val dailyLogs: StateFlow<Map<LocalDate, DailyLog>>
    val settings: StateFlow<CycleSettings>

    suspend fun upsertPeriod(entry: PeriodEntry)
    suspend fun deletePeriod(id: Long)
    suspend fun startPeriodOn(date: LocalDate)
    suspend fun endActivePeriodOn(date: LocalDate)
    suspend fun upsertDailyLog(log: DailyLog)
    suspend fun deleteDailyLog(date: LocalDate)
    suspend fun updateSettings(settings: CycleSettings)
    suspend fun clearAllData()
    suspend fun restoreBackup(backup: PeriodTrackerBackup, replaceExisting: Boolean): RestoreStats
}

class LocalPeriodRepository private constructor(
    private val appContext: Context,
    private val dbHelper: PeriodDatabaseHelper
) : PeriodRepository {

    private val _periods = MutableStateFlow(dbHelper.getAllPeriods())
    override val periods: StateFlow<List<PeriodEntry>> = _periods.asStateFlow()

    private val _dailyLogs = MutableStateFlow(dbHelper.getAllDailyLogs())
    override val dailyLogs: StateFlow<Map<LocalDate, DailyLog>> = _dailyLogs.asStateFlow()

    private val _settings = MutableStateFlow(dbHelper.getSettings())
    override val settings: StateFlow<CycleSettings> = _settings.asStateFlow()

    init {
        syncReminderSchedule()
    }

    override suspend fun upsertPeriod(entry: PeriodEntry) {
        withContext(Dispatchers.IO) {
            val normalizedEnd = entry.endDate?.let { end ->
                if (end.isBefore(entry.startDate)) entry.startDate else end
            }
            dbHelper.upsertPeriod(entry.copy(endDate = normalizedEnd))
            refreshData()
        }
    }

    override suspend fun deletePeriod(id: Long) {
        withContext(Dispatchers.IO) {
            dbHelper.deletePeriod(id)
            refreshData()
        }
    }

    override suspend fun startPeriodOn(date: LocalDate) {
        withContext(Dispatchers.IO) {
            val currentPeriods = dbHelper.getAllPeriods()
            val defaultPeriodDays = _settings.value.defaultPeriodLengthDays

            // Close any earlier open period cleanly so only one period remains ongoing
            currentPeriods
                .filter { it.endDate == null && it.startDate.isBefore(date) }
                .forEach { openEntry ->
                    val autoEnd = openEntry.startDate.plusDays((defaultPeriodDays - 1).toLong())
                    val safeEnd = if (autoEnd.isBefore(date)) autoEnd else date.minusDays(1)
                    dbHelper.upsertPeriod(openEntry.copy(endDate = safeEnd))
                }

            val existingSameDay = currentPeriods.firstOrNull { it.startDate == date }
            if (existingSameDay == null) {
                dbHelper.upsertPeriod(
                    PeriodEntry(
                        startDate = date,
                        endDate = null,
                        flowLevel = FlowLevel.MEDIUM
                    )
                )
            }
            refreshData()
        }
    }

    override suspend fun endActivePeriodOn(date: LocalDate) {
        withContext(Dispatchers.IO) {
            val currentPeriods = dbHelper.getAllPeriods()
            val active = currentPeriods.firstOrNull { it.endDate == null }
                ?: currentPeriods.firstOrNull { !date.isBefore(it.startDate) && (it.endDate == null || !date.isAfter(it.endDate)) }

            if (active != null) {
                val safeEnd = if (date.isBefore(active.startDate)) active.startDate else date
                dbHelper.upsertPeriod(active.copy(endDate = safeEnd))
                refreshData()
            }
        }
    }

    override suspend fun upsertDailyLog(log: DailyLog) {
        withContext(Dispatchers.IO) {
            dbHelper.upsertDailyLog(log)
            _dailyLogs.value = dbHelper.getAllDailyLogs()
        }
    }

    override suspend fun deleteDailyLog(date: LocalDate) {
        withContext(Dispatchers.IO) {
            dbHelper.deleteDailyLog(date)
            _dailyLogs.value = dbHelper.getAllDailyLogs()
        }
    }

    override suspend fun updateSettings(settings: CycleSettings) {
        withContext(Dispatchers.IO) {
            val previous = _settings.value
            dbHelper.saveSettings(settings)
            val updated = dbHelper.getSettings()
            _settings.value = updated
            if (previous.reminderDaysBefore != updated.reminderDaysBefore ||
                previous.reminderHour != updated.reminderHour ||
                (!previous.reminderEnabled && updated.reminderEnabled)
            ) {
                dbHelper.setLastNotifiedPredictedStart(null)
            }
            syncReminderSchedule()
        }
    }

    override suspend fun clearAllData() {
        withContext(Dispatchers.IO) {
            dbHelper.clearAllData()
            dbHelper.setLastNotifiedPredictedStart(null)
            refreshData()
        }
    }

    override suspend fun restoreBackup(
        backup: PeriodTrackerBackup,
        replaceExisting: Boolean
    ): RestoreStats {
        return withContext(Dispatchers.IO) {
            dbHelper.restoreBackup(
                periods = backup.periods,
                dailyLogs = backup.dailyLogs,
                settings = backup.settings,
                replaceExisting = replaceExisting
            )
            _settings.value = dbHelper.getSettings()
            refreshData()
            RestoreStats(
                periodsCount = backup.periods.size,
                dailyLogsCount = backup.dailyLogs.size,
                replacedExisting = replaceExisting
            )
        }
    }

    private fun refreshData() {
        _periods.value = dbHelper.getAllPeriods()
        _dailyLogs.value = dbHelper.getAllDailyLogs()
        syncReminderSchedule()
    }

    private fun syncReminderSchedule() {
        PeriodReminderScheduler.scheduleOrCancel(
            context = appContext,
            periods = _periods.value,
            settings = _settings.value,
            lastNotifiedPredictedStartIso = dbHelper.getLastNotifiedPredictedStart()
        )
    }

    companion object {
        @Volatile
        private var instance: LocalPeriodRepository? = null

        fun getInstance(context: Context): LocalPeriodRepository {
            val appCtx = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: LocalPeriodRepository(
                    appContext = appCtx,
                    dbHelper = PeriodDatabaseHelper(appCtx)
                ).also { instance = it }
            }
        }
    }
}
