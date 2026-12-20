package com.example.periodtracker.data.backup

import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object PeriodBackupManager {

    fun exportPlainJson(
        periods: List<PeriodEntry>,
        dailyLogs: Map<LocalDate, DailyLog>,
        settings: CycleSettings,
        exportedAt: LocalDateTime = LocalDateTime.now()
    ): String {
        val backup = PeriodTrackerBackup(
            version = PeriodTrackerBackup.CURRENT_VERSION,
            exportedAt = exportedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            settings = settings,
            periods = periods.sortedBy { it.startDate },
            dailyLogs = dailyLogs.values.filter { !it.isEmpty }.sortedBy { it.date }
        )
        return BackupJsonCodec.encodePlainBackup(backup)
    }

    fun exportEncryptedJson(
        periods: List<PeriodEntry>,
        dailyLogs: Map<LocalDate, DailyLog>,
        settings: CycleSettings,
        password: String,
        exportedAt: LocalDateTime = LocalDateTime.now()
    ): String {
        val plainJson = exportPlainJson(periods, dailyLogs, settings, exportedAt)
        val envelope = BackupCrypto.encrypt(plainJson, password)
        return BackupJsonCodec.encodeEncryptedEnvelope(envelope)
    }

    fun parseBackup(rawText: String): BackupParseResult {
        return BackupJsonCodec.parseBackupFile(rawText)
    }

    fun decryptBackup(envelope: EncryptedBackupEnvelope, password: String): PeriodTrackerBackup {
        val plainJson = BackupCrypto.decrypt(envelope, password)
        return when (val result = BackupJsonCodec.parseBackupFile(plainJson)) {
            is BackupParseResult.Plain -> result.backup
            is BackupParseResult.Encrypted ->
                throw BackupFormatException("Μη έγκυρη εσωτερική μορφή αντιγράφου ασφαλείας.")
        }
    }
}

object BackupJsonCodec {

    fun encodePlainBackup(backup: PeriodTrackerBackup): String {
        val root = linkedMapOf<String, Any?>(
            "format" to PeriodTrackerBackup.FORMAT_ID,
            "version" to backup.version,
            "encrypted" to false,
            "exportedAt" to backup.exportedAt,
            "settings" to linkedMapOf(
                "defaultCycleLengthDays" to backup.settings.defaultCycleLengthDays,
                "defaultPeriodLengthDays" to backup.settings.defaultPeriodLengthDays,
                "showFertilityWindow" to backup.settings.showFertilityWindow,
                "reminderEnabled" to backup.settings.reminderEnabled,
                "reminderDaysBefore" to backup.settings.reminderDaysBefore,
                "reminderHour" to backup.settings.reminderHour
            ),
            "periods" to backup.periods.map { entry ->
                linkedMapOf(
                    "startDate" to entry.startDate.toString(),
                    "endDate" to entry.endDate?.toString(),
                    "flowLevel" to entry.flowLevel.name,
                    "symptoms" to entry.symptoms.map { it.name }.sorted(),
                    "mood" to entry.mood?.name,
                    "notes" to entry.notes
                )
            },
            "dailyLogs" to backup.dailyLogs.filter { !it.isEmpty }.map { log ->
                linkedMapOf(
                    "date" to log.date.toString(),
                    "flowLevel" to log.flowLevel.name,
                    "symptoms" to log.symptoms.map { it.name }.sorted(),
                    "mood" to log.mood?.name,
                    "notes" to log.notes
                )
            }
        )
        return writeJson(root)
    }

    fun encodeEncryptedEnvelope(envelope: EncryptedBackupEnvelope): String {
        val root = linkedMapOf<String, Any?>(
            "format" to PeriodTrackerBackup.FORMAT_ID,
            "version" to envelope.version,
            "encrypted" to true,
            "kdf" to envelope.kdf,
            "iterations" to envelope.iterations,
            "cipher" to envelope.cipher,
            "salt" to envelope.saltBase64,
            "iv" to envelope.ivBase64,
            "ciphertext" to envelope.ciphertextBase64
        )
        return writeJson(root)
    }

    fun parseBackupFile(rawText: String): BackupParseResult {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) {
            throw BackupFormatException("Το αρχείο είναι κενό.")
        }

        val parsed = try {
            MiniJsonParser(trimmed).parseRootObject()
        } catch (e: BackupFormatException) {
            throw e
        } catch (e: Exception) {
            throw BackupFormatException("Το αρχείο δεν είναι έγκυρο JSON.", e)
        }

        val format = parsed.stringOrNull("format")
        if (format != PeriodTrackerBackup.FORMAT_ID) {
            throw BackupFormatException("Το αρχείο δεν είναι αντίγραφο ασφαλείας του PeriodTracker.")
        }

        val version = parsed.intOrNull("version")
            ?: throw BackupFormatException("Λείπει η έκδοση μορφής αντιγράφου.")
        if (version > PeriodTrackerBackup.CURRENT_VERSION || version < 1) {
            throw BackupFormatException("Μη υποστηριζόμενη έκδοση αντιγράφου ($version).")
        }

        val isEncrypted = parsed.booleanOrNull("encrypted") ?: false
        if (isEncrypted) {
            val envelope = EncryptedBackupEnvelope(
                version = version,
                kdf = parsed.stringOrNull("kdf")
                    ?: throw BackupFormatException("Λείπει ο αλγόριθμος KDF."),
                iterations = parsed.intOrNull("iterations")
                    ?: throw BackupFormatException("Λείπουν οι επαναλήψεις KDF."),
                cipher = parsed.stringOrNull("cipher")
                    ?: throw BackupFormatException("Λείπει ο αλγόριθμος κρυπτογράφησης."),
                saltBase64 = parsed.stringOrNull("salt")
                    ?: throw BackupFormatException("Λείπει το salt."),
                ivBase64 = parsed.stringOrNull("iv")
                    ?: throw BackupFormatException("Λείπει το IV."),
                ciphertextBase64 = parsed.stringOrNull("ciphertext")
                    ?: throw BackupFormatException("Λείπουν τα κρυπτογραφημένα δεδομένα.")
            )
            return BackupParseResult.Encrypted(envelope)
        }

        val exportedAt = parsed.stringOrNull("exportedAt").orEmpty()
        val settingsMap = parsed.objectOrNull("settings")
        val settings = if (settingsMap != null) {
            CycleSettings(
                defaultCycleLengthDays = (settingsMap.intOrNull("defaultCycleLengthDays") ?: 28).coerceIn(20, 45),
                defaultPeriodLengthDays = (settingsMap.intOrNull("defaultPeriodLengthDays") ?: 5).coerceIn(2, 12),
                showFertilityWindow = settingsMap.booleanOrNull("showFertilityWindow") ?: true,
                reminderEnabled = settingsMap.booleanOrNull("reminderEnabled") ?: false,
                reminderDaysBefore = (settingsMap.intOrNull("reminderDaysBefore") ?: 2).coerceIn(1, 7),
                reminderHour = (settingsMap.intOrNull("reminderHour") ?: 9).coerceIn(6, 22)
            )
        } else {
            CycleSettings()
        }

        val periods = parsed.arrayOrEmpty("periods").mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val startRaw = obj.stringOrNull("startDate") ?: return@mapNotNull null
            val startDate = runCatching { LocalDate.parse(startRaw) }.getOrNull() ?: return@mapNotNull null
            val endRaw = obj.stringOrNull("endDate")
            val parsedEnd = endRaw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val safeEnd = parsedEnd?.let { if (it.isBefore(startDate)) startDate else it }

            val flow = parseEnum(obj.stringOrNull("flowLevel"), FlowLevel.MEDIUM)
            val symptoms = obj.arrayOrEmpty("symptoms")
                .mapNotNull { s -> (s as? String)?.let { parseEnumOrNull<Symptom>(it) } }
                .toSet()
            val mood = obj.stringOrNull("mood")?.let { parseEnumOrNull<Mood>(it) }
            val notes = obj.stringOrNull("notes").orEmpty()

            PeriodEntry(
                id = 0L,
                startDate = startDate,
                endDate = safeEnd,
                flowLevel = flow,
                symptoms = symptoms,
                mood = mood,
                notes = notes
            )
        }

        val dailyLogs = parsed.arrayOrEmpty("dailyLogs").mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val dateRaw = obj.stringOrNull("date") ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(dateRaw) }.getOrNull() ?: return@mapNotNull null

            val flow = parseEnum(obj.stringOrNull("flowLevel"), FlowLevel.NONE)
            val symptoms = obj.arrayOrEmpty("symptoms")
                .mapNotNull { s -> (s as? String)?.let { parseEnumOrNull<Symptom>(it) } }
                .toSet()
            val mood = obj.stringOrNull("mood")?.let { parseEnumOrNull<Mood>(it) }
            val notes = obj.stringOrNull("notes").orEmpty()

            DailyLog(
                date = date,
                flowLevel = flow,
                symptoms = symptoms,
                mood = mood,
                notes = notes
            ).takeIf { !it.isEmpty }
        }

        return BackupParseResult.Plain(
            PeriodTrackerBackup(
                version = version,
                exportedAt = exportedAt,
                settings = settings,
                periods = periods,
                dailyLogs = dailyLogs
            )
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String?, fallback: T): T {
        if (value == null) return fallback
        return parseEnumOrNull<T>(value) ?: fallback
    }

    private inline fun <reified T : Enum<T>> parseEnumOrNull(value: String): T? {
        return runCatching { enumValueOf<T>(value) }.getOrNull()
    }

    private fun Map<*, *>.stringOrNull(key: String): String? = this[key] as? String

    private fun Map<*, *>.booleanOrNull(key: String): Boolean? = this[key] as? Boolean

    private fun Map<*, *>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()

    private fun Map<*, *>.objectOrNull(key: String): Map<*, *>? = this[key] as? Map<*, *>

    private fun Map<*, *>.arrayOrEmpty(key: String): List<Any?> =
        (this[key] as? List<*>) ?: emptyList()

    // --- Minimal Pure-Kotlin JSON Writer & Parser ---

    private fun writeJson(value: Any?, indent: Int = 0): String {
        val sb = StringBuilder()
        appendJson(sb, value, indent)
        return sb.toString()
    }

    private fun appendJson(sb: StringBuilder, value: Any?, indent: Int) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(if (value) "true" else "false")
            is Number -> sb.append(value.toString())
            is String -> appendEscapedString(sb, value)
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append("{\n")
                val entries = value.entries.toList()
                entries.forEachIndexed { index, (k, v) ->
                    sb.append("  ".repeat(indent + 1))
                    appendEscapedString(sb, k.toString())
                    sb.append(": ")
                    appendJson(sb, v, indent + 1)
                    if (index < entries.lastIndex) sb.append(',')
                    sb.append('\n')
                }
                sb.append("  ".repeat(indent)).append('}')
            }
            is Iterable<*> -> {
                val items = value.toList()
                if (items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append("[\n")
                items.forEachIndexed { index, item ->
                    sb.append("  ".repeat(indent + 1))
                    appendJson(sb, item, indent + 1)
                    if (index < items.lastIndex) sb.append(',')
                    sb.append('\n')
                }
                sb.append("  ".repeat(indent)).append(']')
            }
            else -> appendEscapedString(sb, value.toString())
        }
    }

    private fun appendEscapedString(sb: StringBuilder, text: String) {
        sb.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private class MiniJsonParser(private val input: String) {
        private var pos = 0

        fun parseRootObject(): Map<String, Any?> {
            skipWhitespace()
            val obj = parseObject()
            skipWhitespace()
            if (pos != input.length) {
                throw BackupFormatException("Μη έγκυροι χαρακτήρες στο τέλος του JSON.")
            }
            return obj
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) throw BackupFormatException("Απροσδόκητο τέλος JSON.")
            return when (val ch = input[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw BackupFormatException("Μη αναμενόμενος χαρακτήρας '$ch' στη θέση $pos.")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw BackupFormatException("Αναμενόταν ',' ή '}' στη θέση $pos.")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw BackupFormatException("Αναμενόταν ',' ή ']' στη θέση $pos.")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw BackupFormatException("Ημιτελής ακολουθία διαφυγής.")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) {
                                    throw BackupFormatException("Μη έγκυρη ακολουθία \\u.")
                                }
                                val hex = input.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw BackupFormatException("Μη έγκυρο unicode \\u$hex.")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw BackupFormatException("Άγνωστη ακολουθία \\$esc.")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw BackupFormatException("Ανοικτό αλφαριθμητικό JSON.")
        }

        private fun parseBoolean(): Boolean {
            return if (input.startsWith("true", pos)) {
                pos += 4
                true
            } else if (input.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw BackupFormatException("Μη έγκυρη λογική τιμή στη θέση $pos.")
            }
        }

        private fun parseNull(): Any? {
            if (input.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw BackupFormatException("Μη έγκυρη τιμή null στη θέση $pos.")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (input[pos] == '-') pos++
            while (pos < input.length && input[pos].isDigit()) pos++
            var isDouble = false
            if (pos < input.length && input[pos] == '.') {
                isDouble = true
                pos++
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                isDouble = true
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            val raw = input.substring(start, pos)
            return if (isDouble) {
                raw.toDoubleOrNull() ?: throw BackupFormatException("Μη έγκυρος αριθμός: $raw")
            } else {
                raw.toLongOrNull() ?: throw BackupFormatException("Μη έγκυρος ακέραιος: $raw")
            }
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun expect(expected: Char) {
            if (pos >= input.length || input[pos] != expected) {
                throw BackupFormatException("Αναμενόταν '$expected' στη θέση $pos.")
            }
            pos++
        }
    }
}
