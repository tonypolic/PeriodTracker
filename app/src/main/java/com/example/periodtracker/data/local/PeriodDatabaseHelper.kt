package com.example.periodtracker.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import java.time.LocalDate

class PeriodDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_PERIODS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_START_DATE TEXT NOT NULL,
                $COL_END_DATE TEXT,
                $COL_FLOW_LEVEL TEXT NOT NULL,
                $COL_SYMPTOMS TEXT NOT NULL,
                $COL_MOOD TEXT,
                $COL_NOTES TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_DAILY_LOGS (
                $COL_DATE TEXT PRIMARY KEY,
                $COL_FLOW_LEVEL TEXT NOT NULL,
                $COL_SYMPTOMS TEXT NOT NULL,
                $COL_MOOD TEXT,
                $COL_NOTES TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future migrations go here
    }

    fun getAllPeriods(): List<PeriodEntry> {
        val result = mutableListOf<PeriodEntry>()
        val db = readableDatabase
        db.query(
            TABLE_PERIODS,
            null,
            null,
            null,
            null,
            null,
            "$COL_START_DATE DESC, $COL_ID DESC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val startIdx = cursor.getColumnIndexOrThrow(COL_START_DATE)
            val endIdx = cursor.getColumnIndexOrThrow(COL_END_DATE)
            val flowIdx = cursor.getColumnIndexOrThrow(COL_FLOW_LEVEL)
            val symptomsIdx = cursor.getColumnIndexOrThrow(COL_SYMPTOMS)
            val moodIdx = cursor.getColumnIndexOrThrow(COL_MOOD)
            val notesIdx = cursor.getColumnIndexOrThrow(COL_NOTES)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val startDate = LocalDate.parse(cursor.getString(startIdx))
                val endDateStr = if (cursor.isNull(endIdx)) null else cursor.getString(endIdx)
                val endDate = endDateStr?.let { LocalDate.parse(it) }
                val flowLevel = parseEnum(cursor.getString(flowIdx), FlowLevel.MEDIUM)
                val symptoms = parseSymptoms(cursor.getString(symptomsIdx))
                val moodStr = if (cursor.isNull(moodIdx)) null else cursor.getString(moodIdx)
                val mood = moodStr?.let { parseEnumOrNull<Mood>(it) }
                val notes = cursor.getString(notesIdx)

                result.add(
                    PeriodEntry(
                        id = id,
                        startDate = startDate,
                        endDate = endDate,
                        flowLevel = flowLevel,
                        symptoms = symptoms,
                        mood = mood,
                        notes = notes
                    )
                )
            }
        }
        return result
    }

    fun upsertPeriod(entry: PeriodEntry): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_START_DATE, entry.startDate.toString())
            if (entry.endDate != null) {
                put(COL_END_DATE, entry.endDate.toString())
            } else {
                putNull(COL_END_DATE)
            }
            put(COL_FLOW_LEVEL, entry.flowLevel.name)
            put(COL_SYMPTOMS, entry.symptoms.joinToString(",") { it.name })
            if (entry.mood != null) {
                put(COL_MOOD, entry.mood.name)
            } else {
                putNull(COL_MOOD)
            }
            put(COL_NOTES, entry.notes)
        }

        return if (entry.id == 0L) {
            db.insert(TABLE_PERIODS, null, values)
        } else {
            val updated = db.update(
                TABLE_PERIODS,
                values,
                "$COL_ID = ?",
                arrayOf(entry.id.toString())
            )
            if (updated == 0) {
                db.insert(TABLE_PERIODS, null, values)
            } else {
                entry.id
            }
        }
    }

    fun deletePeriod(id: Long) {
        writableDatabase.delete(TABLE_PERIODS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun getAllDailyLogs(): Map<LocalDate, DailyLog> {
        val result = mutableMapOf<LocalDate, DailyLog>()
        val db = readableDatabase
        db.query(
            TABLE_DAILY_LOGS,
            null,
            null,
            null,
            null,
            null,
            "$COL_DATE DESC"
        ).use { cursor ->
            val dateIdx = cursor.getColumnIndexOrThrow(COL_DATE)
            val flowIdx = cursor.getColumnIndexOrThrow(COL_FLOW_LEVEL)
            val symptomsIdx = cursor.getColumnIndexOrThrow(COL_SYMPTOMS)
            val moodIdx = cursor.getColumnIndexOrThrow(COL_MOOD)
            val notesIdx = cursor.getColumnIndexOrThrow(COL_NOTES)

            while (cursor.moveToNext()) {
                val date = LocalDate.parse(cursor.getString(dateIdx))
                val flowLevel = parseEnum(cursor.getString(flowIdx), FlowLevel.NONE)
                val symptoms = parseSymptoms(cursor.getString(symptomsIdx))
                val moodStr = if (cursor.isNull(moodIdx)) null else cursor.getString(moodIdx)
                val mood = moodStr?.let { parseEnumOrNull<Mood>(it) }
                val notes = cursor.getString(notesIdx)

                val log = DailyLog(
                    date = date,
                    flowLevel = flowLevel,
                    symptoms = symptoms,
                    mood = mood,
                    notes = notes
                )
                if (!log.isEmpty) {
                    result[date] = log
                }
            }
        }
        return result
    }

    fun upsertDailyLog(log: DailyLog) {
        val db = writableDatabase
        if (log.isEmpty) {
            db.delete(TABLE_DAILY_LOGS, "$COL_DATE = ?", arrayOf(log.date.toString()))
            return
        }
        val values = ContentValues().apply {
            put(COL_DATE, log.date.toString())
            put(COL_FLOW_LEVEL, log.flowLevel.name)
            put(COL_SYMPTOMS, log.symptoms.joinToString(",") { it.name })
            if (log.mood != null) {
                put(COL_MOOD, log.mood.name)
            } else {
                putNull(COL_MOOD)
            }
            put(COL_NOTES, log.notes)
        }
        db.insertWithOnConflict(TABLE_DAILY_LOGS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteDailyLog(date: LocalDate) {
        writableDatabase.delete(TABLE_DAILY_LOGS, "$COL_DATE = ?", arrayOf(date.toString()))
    }

    fun getSettings(): CycleSettings {
        return CycleSettings(
            defaultCycleLengthDays = prefs.getInt(KEY_DEFAULT_CYCLE_LEN, 28).coerceIn(20, 45),
            defaultPeriodLengthDays = prefs.getInt(KEY_DEFAULT_PERIOD_LEN, 5).coerceIn(2, 12),
            showFertilityWindow = prefs.getBoolean(KEY_SHOW_FERTILITY, true),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderDaysBefore = prefs.getInt(KEY_REMINDER_DAYS_BEFORE, 2).coerceIn(1, 7),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 9).coerceIn(6, 22)
        )
    }

    fun saveSettings(settings: CycleSettings) {
        prefs.edit()
            .putInt(KEY_DEFAULT_CYCLE_LEN, settings.defaultCycleLengthDays.coerceIn(20, 45))
            .putInt(KEY_DEFAULT_PERIOD_LEN, settings.defaultPeriodLengthDays.coerceIn(2, 12))
            .putBoolean(KEY_SHOW_FERTILITY, settings.showFertilityWindow)
            .putBoolean(KEY_REMINDER_ENABLED, settings.reminderEnabled)
            .putInt(KEY_REMINDER_DAYS_BEFORE, settings.reminderDaysBefore.coerceIn(1, 7))
            .putInt(KEY_REMINDER_HOUR, settings.reminderHour.coerceIn(6, 22))
            .apply()
    }

    fun getLastNotifiedPredictedStart(): String? {
        return prefs.getString(KEY_LAST_NOTIFIED_START, null)
    }

    fun setLastNotifiedPredictedStart(predictedStartIso: String?) {
        prefs.edit()
            .putString(KEY_LAST_NOTIFIED_START, predictedStartIso)
            .apply()
    }

    fun clearAllData() {
        writableDatabase.apply {
            delete(TABLE_PERIODS, null, null)
            delete(TABLE_DAILY_LOGS, null, null)
        }
    }

    fun restoreBackup(
        periods: List<PeriodEntry>,
        dailyLogs: List<DailyLog>,
        settings: CycleSettings,
        replaceExisting: Boolean
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (replaceExisting) {
                db.delete(TABLE_PERIODS, null, null)
                db.delete(TABLE_DAILY_LOGS, null, null)
                periods.sortedBy { it.startDate }.forEach { entry ->
                    upsertPeriodInternal(db, entry.copy(id = 0L))
                }
                dailyLogs.filter { !it.isEmpty }.forEach { log ->
                    upsertDailyLogInternal(db, log)
                }
                saveSettings(settings)
            } else {
                val existingByStart = getAllPeriods().associateBy { it.startDate }
                periods.sortedBy { it.startDate }.forEach { entry ->
                    val existing = existingByStart[entry.startDate]
                    if (existing != null) {
                        upsertPeriodInternal(db, entry.copy(id = existing.id))
                    } else {
                        upsertPeriodInternal(db, entry.copy(id = 0L))
                    }
                }
                dailyLogs.filter { !it.isEmpty }.forEach { log ->
                    upsertDailyLogInternal(db, log)
                }
            }
            setLastNotifiedPredictedStart(null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun upsertPeriodInternal(db: SQLiteDatabase, entry: PeriodEntry): Long {
        val normalizedEnd = entry.endDate?.let { end ->
            if (end.isBefore(entry.startDate)) entry.startDate else end
        }
        val values = ContentValues().apply {
            put(COL_START_DATE, entry.startDate.toString())
            if (normalizedEnd != null) {
                put(COL_END_DATE, normalizedEnd.toString())
            } else {
                putNull(COL_END_DATE)
            }
            put(COL_FLOW_LEVEL, entry.flowLevel.name)
            put(COL_SYMPTOMS, entry.symptoms.joinToString(",") { it.name })
            if (entry.mood != null) {
                put(COL_MOOD, entry.mood.name)
            } else {
                putNull(COL_MOOD)
            }
            put(COL_NOTES, entry.notes)
        }
        return if (entry.id == 0L) {
            db.insert(TABLE_PERIODS, null, values)
        } else {
            val updated = db.update(
                TABLE_PERIODS,
                values,
                "$COL_ID = ?",
                arrayOf(entry.id.toString())
            )
            if (updated == 0) {
                db.insert(TABLE_PERIODS, null, values)
            } else {
                entry.id
            }
        }
    }

    private fun upsertDailyLogInternal(db: SQLiteDatabase, log: DailyLog) {
        if (log.isEmpty) {
            db.delete(TABLE_DAILY_LOGS, "$COL_DATE = ?", arrayOf(log.date.toString()))
            return
        }
        val values = ContentValues().apply {
            put(COL_DATE, log.date.toString())
            put(COL_FLOW_LEVEL, log.flowLevel.name)
            put(COL_SYMPTOMS, log.symptoms.joinToString(",") { it.name })
            if (log.mood != null) {
                put(COL_MOOD, log.mood.name)
            } else {
                putNull(COL_MOOD)
            }
            put(COL_NOTES, log.notes)
        }
        db.insertWithOnConflict(TABLE_DAILY_LOGS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun parseSymptoms(raw: String): Set<Symptom> {
        if (raw.isBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { token -> parseEnumOrNull<Symptom>(token.trim()) }
            .toSet()
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String, fallback: T): T {
        return parseEnumOrNull<T>(value) ?: fallback
    }

    private inline fun <reified T : Enum<T>> parseEnumOrNull(value: String): T? {
        return runCatching { enumValueOf<T>(value) }.getOrNull()
    }

    companion object {
        private const val DATABASE_NAME = "period_tracker.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_PERIODS = "periods"
        private const val TABLE_DAILY_LOGS = "daily_logs"

        private const val COL_ID = "id"
        private const val COL_START_DATE = "start_date"
        private const val COL_END_DATE = "end_date"
        private const val COL_DATE = "date"
        private const val COL_FLOW_LEVEL = "flow_level"
        private const val COL_SYMPTOMS = "symptoms"
        private const val COL_MOOD = "mood"
        private const val COL_NOTES = "notes"

        private const val PREFS_NAME = "period_tracker_settings"
        private const val KEY_DEFAULT_CYCLE_LEN = "default_cycle_length"
        private const val KEY_DEFAULT_PERIOD_LEN = "default_period_length"
        private const val KEY_SHOW_FERTILITY = "show_fertility_window"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_DAYS_BEFORE = "reminder_days_before"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_LAST_NOTIFIED_START = "last_notified_predicted_start"
    }
}
