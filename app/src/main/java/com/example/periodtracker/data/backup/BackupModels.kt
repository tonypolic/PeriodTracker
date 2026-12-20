package com.example.periodtracker.data.backup

import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.PeriodEntry

data class PeriodTrackerBackup(
    val version: Int = CURRENT_VERSION,
    val exportedAt: String,
    val settings: CycleSettings,
    val periods: List<PeriodEntry>,
    val dailyLogs: List<DailyLog>
) {
    companion object {
        const val FORMAT_ID = "periodtracker-backup"
        const val CURRENT_VERSION = 1
    }
}

data class EncryptedBackupEnvelope(
    val version: Int,
    val kdf: String,
    val iterations: Int,
    val cipher: String,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

sealed interface BackupParseResult {
    data class Plain(val backup: PeriodTrackerBackup) : BackupParseResult
    data class Encrypted(val envelope: EncryptedBackupEnvelope) : BackupParseResult
}

data class RestoreStats(
    val periodsCount: Int,
    val dailyLogsCount: Int,
    val replacedExisting: Boolean
)

class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

class BackupDecryptionException(message: String, cause: Throwable? = null) : Exception(message, cause)

enum class ReportRange(val labelGr: String, val months: Long?) {
    LAST_3_MONTHS("3 μήνες", 3),
    LAST_6_MONTHS("6 μήνες", 6),
    LAST_12_MONTHS("12 μήνες", 12),
    ALL("Όλα", null)
}
