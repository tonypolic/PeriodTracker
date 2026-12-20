package com.example.periodtracker

import com.example.periodtracker.data.backup.BackupDecryptionException
import com.example.periodtracker.data.backup.BackupFormatException
import com.example.periodtracker.data.backup.BackupJsonCodec
import com.example.periodtracker.data.backup.BackupParseResult
import com.example.periodtracker.data.backup.PeriodBackupManager
import com.example.periodtracker.data.backup.PeriodReportExporter
import com.example.periodtracker.data.backup.ReportRange
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class BackupAndReportTest {

    private val sampleSettings = CycleSettings(
        defaultCycleLengthDays = 29,
        defaultPeriodLengthDays = 5,
        showFertilityWindow = true,
        reminderEnabled = true,
        reminderDaysBefore = 3,
        reminderHour = 10
    )

    private val samplePeriods = listOf(
        PeriodEntry(
            id = 1,
            startDate = LocalDate.of(2026, 11, 10),
            endDate = LocalDate.of(2026, 11, 14),
            flowLevel = FlowLevel.HEAVY,
            symptoms = setOf(Symptom.CRAMPS, Symptom.HEADACHE),
            mood = Mood.TIRED,
            notes = "Σημείωση με \"εισαγωγικά\", κόμμα\nκαι αλλαγή γραμμής"
        ),
        PeriodEntry(
            id = 2,
            startDate = LocalDate.of(2026, 12, 9),
            endDate = null,
            flowLevel = FlowLevel.MEDIUM,
            symptoms = setOf(Symptom.BLOATING),
            mood = Mood.CALM,
            notes = "Σε εξέλιξη"
        )
    )

    private val sampleLogs = mapOf(
        LocalDate.of(2026, 12, 17) to DailyLog(
            date = LocalDate.of(2026, 12, 17),
            flowLevel = FlowLevel.SPOTTING,
            symptoms = setOf(Symptom.FATIGUE, Symptom.BACK_PAIN),
            mood = Mood.HAPPY,
            notes = "Πρωινή παρατήρηση"
        )
    )

    @Test
    fun `plain json backup round trip preserves periods logs and settings`() {
        val json = PeriodBackupManager.exportPlainJson(
            periods = samplePeriods,
            dailyLogs = sampleLogs,
            settings = sampleSettings,
            exportedAt = LocalDateTime.of(2026, 12, 17, 22, 30)
        )

        val parsed = PeriodBackupManager.parseBackup(json)
        assertTrue(parsed is BackupParseResult.Plain)
        val backup = (parsed as BackupParseResult.Plain).backup

        assertEquals(sampleSettings, backup.settings)
        assertEquals(2, backup.periods.size)
        assertEquals(LocalDate.of(2026, 11, 10), backup.periods[0].startDate)
        assertEquals(
            "Σημείωση με \"εισαγωγικά\", κόμμα\nκαι αλλαγή γραμμής",
            backup.periods[0].notes
        )
        assertEquals(setOf(Symptom.CRAMPS, Symptom.HEADACHE), backup.periods[0].symptoms)
        assertEquals(1, backup.dailyLogs.size)
        assertEquals(FlowLevel.SPOTTING, backup.dailyLogs[0].flowLevel)
    }

    @Test
    fun `encrypted json backup round trip succeeds with correct password`() {
        val json = PeriodBackupManager.exportEncryptedJson(
            periods = samplePeriods,
            dailyLogs = sampleLogs,
            settings = sampleSettings,
            password = "MySecretPassword123!"
        )

        val parsed = PeriodBackupManager.parseBackup(json)
        assertTrue(parsed is BackupParseResult.Encrypted)
        val envelope = (parsed as BackupParseResult.Encrypted).envelope

        val restored = PeriodBackupManager.decryptBackup(envelope, "MySecretPassword123!")
        assertEquals(sampleSettings, restored.settings)
        assertEquals(2, restored.periods.size)
        assertEquals(1, restored.dailyLogs.size)
        assertEquals(Mood.TIRED, restored.periods[0].mood)
    }

    @Test(expected = BackupDecryptionException::class)
    fun `encrypted json backup rejects wrong password`() {
        val json = PeriodBackupManager.exportEncryptedJson(
            periods = samplePeriods,
            dailyLogs = sampleLogs,
            settings = sampleSettings,
            password = "correct-password"
        )
        val envelope = (PeriodBackupManager.parseBackup(json) as BackupParseResult.Encrypted).envelope
        PeriodBackupManager.decryptBackup(envelope, "wrong-password")
    }

    @Test(expected = BackupDecryptionException::class)
    fun `encrypted json backup detects tampered ciphertext`() {
        val json = PeriodBackupManager.exportEncryptedJson(
            periods = samplePeriods,
            dailyLogs = sampleLogs,
            settings = sampleSettings,
            password = "secret"
        )
        val envelope = (PeriodBackupManager.parseBackup(json) as BackupParseResult.Encrypted).envelope
        val tamperedCiphertext = envelope.ciphertextBase64.dropLast(4) + "AAAA"
        val tampered = envelope.copy(ciphertextBase64 = tamperedCiphertext)
        PeriodBackupManager.decryptBackup(tampered, "secret")
    }

    @Test(expected = BackupFormatException::class)
    fun `invalid backup format throws BackupFormatException`() {
        BackupJsonCodec.parseBackupFile("""{"format":"other-app","version":1}""")
    }

    @Test
    fun `csv report starts with utf8 bom and formats cycle length and escaped notes`() {
        val csv = PeriodReportExporter.buildCsvReport(
            periods = samplePeriods,
            dailyLogs = sampleLogs,
            today = LocalDate.of(2026, 12, 17)
        )

        assertTrue(csv.startsWith("\uFEFF"))
        val lines = csv.removePrefix("\uFEFF").trim().lines()
        // Header + 2 periods + 1 daily log = 4 lines
        assertEquals(4, lines.size)
        assertTrue(lines[0].contains("Ημερομηνία Έναρξης"))
        assertTrue(lines[1].contains("2026-12-09"))
        // Cycle length between 2026-11-10 and 2026-12-09 is 29 days
        assertTrue(lines[2].contains(",29,"))
        // Escaped quotes & commas inside note
        assertTrue(lines[2].contains("\"\"εισαγωγικά\"\""))
        assertTrue(lines[3].contains("Ημερήσια καταγραφή"))
    }

    @Test
    fun `csv report range filter keeps cycle length from prior out-of-range period`() {
        val olderPeriod = PeriodEntry(
            id = 3,
            startDate = LocalDate.of(2026, 7, 10),
            endDate = LocalDate.of(2026, 7, 14),
            flowLevel = FlowLevel.MEDIUM
        )
        val midPeriod = PeriodEntry(
            id = 4,
            startDate = LocalDate.of(2026, 10, 12),
            endDate = LocalDate.of(2026, 10, 16),
            flowLevel = FlowLevel.MEDIUM
        )
        val allPeriods = samplePeriods + listOf(olderPeriod, midPeriod)
        val oldLog = LocalDate.of(2026, 7, 12) to DailyLog(
            date = LocalDate.of(2026, 7, 12),
            notes = "Παλιά σημείωση"
        )

        val csv3Months = PeriodReportExporter.buildCsvReport(
            periods = allPeriods,
            dailyLogs = sampleLogs + oldLog,
            today = LocalDate.of(2026, 12, 17),
            range = ReportRange.LAST_3_MONTHS
        )

        val lines = csv3Months.removePrefix("\uFEFF").trim().lines()
        // Header + 3 periods (Dec, Nov, Oct; July excluded) + 1 daily log (Dec; July excluded) = 5 lines
        assertEquals(5, lines.size)
        // Cycle length from Oct 12 to Nov 10 is 29 days, computed across full dataset
        assertTrue(lines[3].contains("2026-10-12"))
        assertTrue(lines[3].contains(",29,"))
        assertTrue(!csv3Months.contains("2026-07-10"))
        assertTrue(!csv3Months.contains("Παλιά σημείωση"))
    }
}
