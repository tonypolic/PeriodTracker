package com.example.periodtracker.data.backup

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.CycleSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDate

object ExportImportHelper {

    private const val MAX_IMPORT_BYTES = 10 * 1024 * 1024 // 10 MB

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String) {
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            } ?: throw IllegalStateException("Δεν ήταν δυνατό το άνοιγμα του προορισμού εγγραφής.")
        }
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): String {
        return withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            resolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > MAX_IMPORT_BYTES) {
                    throw BackupFormatException("Το αρχείο είναι πολύ μεγάλο για εισαγωγή.")
                }
                String(bytes, StandardCharsets.UTF_8)
            } ?: throw IllegalStateException("Δεν ήταν δυνατή η ανάγνωση του επιλεγμένου αρχείου.")
        }
    }

    suspend fun writePdfToUri(
        context: Context,
        uri: Uri,
        periods: List<PeriodEntry>,
        dailyLogs: Map<LocalDate, DailyLog>,
        summary: CycleSummary,
        settings: CycleSettings,
        range: ReportRange = ReportRange.ALL,
        generatedAt: LocalDate = LocalDate.now()
    ) {
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            resolver.openOutputStream(uri)?.use { stream ->
                PeriodReportExporter.writePdfMedicalReport(
                    outputStream = stream,
                    periods = periods,
                    dailyLogs = dailyLogs,
                    summary = summary,
                    settings = settings,
                    range = range,
                    generatedAt = generatedAt
                )
                stream.flush()
            } ?: throw IllegalStateException("Δεν ήταν δυνατή η δημιουργία του αρχείου PDF.")
        }
    }

    suspend fun createShareableTextFileUri(
        context: Context,
        fileName: String,
        content: String
    ): Uri {
        return withContext(Dispatchers.IO) {
            val exportDir = prepareExportDir(context)
            val file = File(exportDir, fileName)
            file.writeText(content, StandardCharsets.UTF_8)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    suspend fun createShareablePdfUri(
        context: Context,
        fileName: String,
        periods: List<PeriodEntry>,
        dailyLogs: Map<LocalDate, DailyLog>,
        summary: CycleSummary,
        settings: CycleSettings,
        range: ReportRange = ReportRange.ALL,
        generatedAt: LocalDate = LocalDate.now()
    ): Uri {
        return withContext(Dispatchers.IO) {
            val exportDir = prepareExportDir(context)
            val file = File(exportDir, fileName)
            file.outputStream().use { stream ->
                PeriodReportExporter.writePdfMedicalReport(
                    outputStream = stream,
                    periods = periods,
                    dailyLogs = dailyLogs,
                    summary = summary,
                    settings = settings,
                    range = range,
                    generatedAt = generatedAt
                )
                stream.flush()
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    fun launchShareFileIntent(
        context: Context,
        uri: Uri,
        mimeType: String,
        subject: String,
        chooserTitle: String
    ): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun launchViewPdfIntent(
        context: Context,
        uri: Uri
    ): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Άνοιγμα αναφοράς PDF").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun prepareExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) {
            dir.mkdirs()
        } else {
            // Keep cache clean by removing temporary exports older than 1 day
            val cutoff = System.currentTimeMillis() - 86_400_000L
            dir.listFiles()?.forEach { old ->
                if (old.lastModified() < cutoff) {
                    old.delete()
                }
            }
        }
        return dir
    }
}
