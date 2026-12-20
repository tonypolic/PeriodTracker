package com.example.periodtracker.data.backup

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.DailyLog
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.data.model.Symptom
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import java.io.OutputStream
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object PeriodReportExporter {

    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val MARGIN_H = 36f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = A4_WIDTH - (MARGIN_H * 2)

    fun filterPeriodsForRange(
        periods: List<PeriodEntry>,
        range: ReportRange,
        referenceDate: LocalDate = LocalDate.now()
    ): List<PeriodEntry> {
        val months = range.months ?: return periods
        val cutoff = referenceDate.minusMonths(months)
        return periods.filter { entry ->
            val endOrRef = entry.endDate ?: referenceDate
            !entry.startDate.isBefore(cutoff) || !endOrRef.isBefore(cutoff)
        }
    }

    fun filterDailyLogsForRange(
        dailyLogs: Map<LocalDate, DailyLog>,
        range: ReportRange,
        referenceDate: LocalDate = LocalDate.now()
    ): Map<LocalDate, DailyLog> {
        val months = range.months ?: return dailyLogs
        val cutoff = referenceDate.minusMonths(months)
        return dailyLogs.filterKeys { !it.isBefore(cutoff) }
    }

    fun buildCycleLengthByStartDate(periods: List<PeriodEntry>): Map<LocalDate, Int> {
        if (periods.size < 2) return emptyMap()
        val sortedDesc = periods.sortedByDescending { it.startDate }
        val result = mutableMapOf<LocalDate, Int>()
        for (index in 1 until sortedDesc.size) {
            val current = sortedDesc[index]
            val next = sortedDesc[index - 1]
            val days = ChronoUnit.DAYS.between(current.startDate, next.startDate).toInt()
            if (days in 15..90) {
                result[current.startDate] = days
            }
        }
        return result
    }

    fun buildCsvReport(
        periods: List<PeriodEntry>,
        dailyLogs: Map<LocalDate, DailyLog>,
        today: LocalDate = LocalDate.now(),
        range: ReportRange = ReportRange.ALL
    ): String {
        val cycleLengthsByStart = buildCycleLengthByStartDate(periods)
        val filteredPeriods = filterPeriodsForRange(periods, range, today)
        val filteredLogs = filterDailyLogsForRange(dailyLogs, range, today)

        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel on Windows/Mac renders Greek characters accurately
        sb.append('\uFEFF')
        sb.appendLine(
            listOf(
                "Τύπος",
                "Ημερομηνία Έναρξης",
                "Ημερομηνία Λήξης",
                "Διάρκεια (ημ.)",
                "Κύκλος (ημ.)",
                "Ένταση Ροής",
                "Συμπτώματα",
                "Διάθεση",
                "Σημειώσεις"
            ).joinToString(",") { escapeCsv(it) }
        )

        val sortedPeriodsDesc = filteredPeriods.sortedByDescending { it.startDate }
        sortedPeriodsDesc.forEach { entry ->
            val cycleDays = cycleLengthsByStart[entry.startDate]?.toString().orEmpty()
            val row = listOf(
                "Περίοδος",
                entry.startDate.toString(),
                entry.endDate?.toString() ?: "Σε εξέλιξη",
                entry.durationDays(today).toString(),
                cycleDays,
                entry.flowLevel.labelGr,
                entry.symptoms.joinToString("; ") { it.labelGr },
                entry.mood?.labelGr.orEmpty(),
                entry.notes
            )
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }

        filteredLogs.values
            .filter { !it.isEmpty }
            .sortedByDescending { it.date }
            .forEach { log ->
                val row = listOf(
                    "Ημερήσια καταγραφή",
                    log.date.toString(),
                    log.date.toString(),
                    "1",
                    "",
                    if (log.flowLevel == FlowLevel.NONE) "" else log.flowLevel.labelGr,
                    log.symptoms.joinToString("; ") { it.labelGr },
                    log.mood?.labelGr.orEmpty(),
                    log.notes
                )
                sb.appendLine(row.joinToString(",") { escapeCsv(it) })
            }

        return sb.toString()
    }

    fun writePdfMedicalReport(
        outputStream: OutputStream,
        periods: List<PeriodEntry>,
        dailyLogs: Map<LocalDate, DailyLog>,
        summary: CycleSummary,
        settings: CycleSettings,
        range: ReportRange = ReportRange.ALL,
        generatedAt: LocalDate = LocalDate.now()
    ) {
        val cycleLengthsByStart = buildCycleLengthByStartDate(periods)
        val filteredPeriods = filterPeriodsForRange(periods, range, generatedAt)
        val filteredLogs = filterDailyLogsForRange(dailyLogs, range, generatedAt)
        val document = PdfDocument()
        try {
            val composer = PdfReportComposer(document, generatedAt, range, cycleLengthsByStart)
            composer.renderReport(filteredPeriods, filteredLogs, summary, settings)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val needsQuotes = clean.contains(',') || clean.contains('"') || clean.contains(';')
        return if (needsQuotes) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private class PdfReportComposer(
        private val document: PdfDocument,
        private val generatedAt: LocalDate,
        private val range: ReportRange,
        private val cycleLengthsByStart: Map<LocalDate, Int>
    ) {
        private val accentColor = Color.rgb(176, 58, 91)
        private val accentTint = Color.rgb(252, 241, 244)
        private val cardBg = Color.rgb(248, 245, 246)
        private val zebraBg = Color.rgb(250, 248, 249)
        private val borderColor = Color.rgb(224, 214, 218)
        private val textPrimary = Color.rgb(34, 28, 30)
        private val textSecondary = Color.rgb(104, 92, 96)

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 235, 240)
            textSize = 10f
        }
        private val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 9.5f
        }
        private val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 8.5f
        }
        private val tableHeaderTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = 0.8f
        }

        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var cursorY = MARGIN_TOP

        fun renderReport(
            periods: List<PeriodEntry>,
            dailyLogs: Map<LocalDate, DailyLog>,
            summary: CycleSummary,
            settings: CycleSettings
        ) {
            startNewPage()
            drawBanner()
            drawSummaryBox(periods, dailyLogs, summary, settings)
            drawSymptomOverview(periods, dailyLogs)
            drawPeriodsTable(periods)
            drawDailyLogsSection(dailyLogs)
            finishCurrentPage()
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas
            cursorY = MARGIN_TOP
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = canvas ?: return

            // Footer line + disclaimer + page number
            val footerY = A4_HEIGHT - 28f
            c.drawLine(MARGIN_H, footerY - 8f, A4_WIDTH - MARGIN_H, footerY - 8f, strokePaint)
            c.drawText(
                "Τοπική εξαγωγή PeriodTracker • Στατιστικές εκτιμήσεις – δεν υποκαθιστά ιατρική διάγνωση",
                MARGIN_H,
                footerY + 4f,
                smallPaint
            )
            val pageLabel = "Σελίδα $pageNumber"
            val labelW = smallPaint.measureText(pageLabel)
            c.drawText(pageLabel, A4_WIDTH - MARGIN_H - labelW, footerY + 4f, smallPaint)

            document.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun ensureSpace(requiredHeight: Float, onNewPage: (() -> Unit)? = null) {
            if (cursorY + requiredHeight > A4_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
                onNewPage?.invoke()
            }
        }

        private fun drawBanner() {
            val c = canvas ?: return
            val bannerHeight = 64f
            fillPaint.color = accentColor
            c.drawRoundRect(
                RectF(MARGIN_H, cursorY, A4_WIDTH - MARGIN_H, cursorY + bannerHeight),
                8f,
                8f,
                fillPaint
            )
            c.drawText(
                "Ιατρική Αναφορά Εμμήνου Ρύσεως",
                MARGIN_H + 16f,
                cursorY + 28f,
                titlePaint
            )
            c.drawText(
                "Εύρος: ${range.labelGr} • Ημερομηνία έκδοσης: ${GreekDateFormatter.formatFullDate(generatedAt)}",
                MARGIN_H + 16f,
                cursorY + 48f,
                subtitlePaint
            )
            cursorY += bannerHeight + 16f
        }

        private fun drawSummaryBox(
            periods: List<PeriodEntry>,
            dailyLogs: Map<LocalDate, DailyLog>,
            summary: CycleSummary,
            settings: CycleSettings
        ) {
            val c = canvas ?: return
            c.drawText("Σύνοψη Κύκλου", MARGIN_H, cursorY + 12f, sectionPaint)
            cursorY += 20f

            val lines = buildList {
                add("Μέση διάρκεια κύκλου: ${summary.averageCycleLength} ημέρες")
                if (summary.minCycleLength != null && summary.maxCycleLength != null) {
                    add("Εύρος κύκλου: ${summary.minCycleLength}–${summary.maxCycleLength} ημέρες (${summary.recordedCyclesCount} κύκλοι)")
                }
                add("Μέση διάρκεια περιόδου: ${summary.averagePeriodLength} ημέρες")
                add("Καταγεγραμμένες περίοδοι: ${periods.size} • Ημερήσιες σημειώσεις: ${dailyLogs.values.count { !it.isEmpty }}")
                summary.nextPredictedStart?.let { nextStart ->
                    val endTxt = summary.nextPredictedEnd?.let { " – ${GreekDateFormatter.formatShortDate(it)}" }.orEmpty()
                    add("Εκτιμώμενη επόμενη περίοδος: ${GreekDateFormatter.formatShortDate(nextStart)}$endTxt")
                }
                if (settings.showFertilityWindow && summary.fertileWindowStart != null && summary.fertileWindowEnd != null) {
                    add(
                        "Εκτιμώμενο γόνιμο παράθυρο: ${GreekDateFormatter.formatShortDate(summary.fertileWindowStart)} – " +
                            GreekDateFormatter.formatShortDate(summary.fertileWindowEnd)
                    )
                }
            }

            val lineHeight = 15f
            val boxHeight = 16f + lines.size * lineHeight
            fillPaint.color = cardBg
            val rect = RectF(MARGIN_H, cursorY, A4_WIDTH - MARGIN_H, cursorY + boxHeight)
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            c.drawRoundRect(rect, 6f, 6f, strokePaint)

            var textY = cursorY + 18f
            lines.forEach { line ->
                c.drawText(line, MARGIN_H + 12f, textY, bodyPaint)
                textY += lineHeight
            }
            cursorY += boxHeight + 16f
        }

        private fun drawSymptomOverview(
            periods: List<PeriodEntry>,
            dailyLogs: Map<LocalDate, DailyLog>
        ) {
            val counts = mutableMapOf<Symptom, Int>()
            periods.forEach { p -> p.symptoms.forEach { s -> counts[s] = (counts[s] ?: 0) + 1 } }
            dailyLogs.values.forEach { d -> d.symptoms.forEach { s -> counts[s] = (counts[s] ?: 0) + 1 } }

            if (counts.isEmpty()) return

            val summaryText = counts.entries
                .sortedByDescending { it.value }
                .joinToString(" • ") { "${it.key.labelGr} (${it.value})" }

            val layout = buildStaticLayout(summaryText, bodyPaint, (CONTENT_WIDTH - 24f).toInt())
            val boxHeight = 20f + layout.height + 12f

            ensureSpace(24f + boxHeight)
            val c = canvas ?: return
            c.drawText("Συχνότητα Συμπτωμάτων", MARGIN_H, cursorY + 12f, sectionPaint)
            cursorY += 20f

            fillPaint.color = accentTint
            val rect = RectF(MARGIN_H, cursorY, A4_WIDTH - MARGIN_H, cursorY + boxHeight)
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            c.drawRoundRect(rect, 6f, 6f, strokePaint)

            c.save()
            c.translate(MARGIN_H + 12f, cursorY + 10f)
            layout.draw(c)
            c.restore()

            cursorY += boxHeight + 16f
        }

        private fun drawPeriodsTable(periods: List<PeriodEntry>) {
            ensureSpace(56f)
            canvas?.drawText("Ιστορικό Περιόδων (${periods.size})", MARGIN_H, cursorY + 12f, sectionPaint)
            cursorY += 20f

            if (periods.isEmpty()) {
                canvas?.drawText("Δεν υπάρχουν καταχωρημένες περίοδοι.", MARGIN_H, cursorY + 12f, bodyPaint)
                cursorY += 24f
                return
            }

            // Column widths summing to CONTENT_WIDTH (523f)
            val colWidths = floatArrayOf(76f, 76f, 44f, 44f, 70f, CONTENT_WIDTH - 310f)
            val headers = listOf("Έναρξη", "Λήξη", "Διάρκ.", "Κύκλος", "Ροή", "Συμπτώματα / Σημειώσεις")

            drawTableHeader(colWidths, headers)

            val sortedDesc = periods.sortedByDescending { it.startDate }
            sortedDesc.forEachIndexed { index, entry ->
                val cycleText = cycleLengthsByStart[entry.startDate]?.let { "$it ημ." } ?: "—"
                val startStr = GreekDateFormatter.formatShortDate(entry.startDate)
                val endStr = entry.endDate?.let { GreekDateFormatter.formatShortDate(it) } ?: "Σε εξέλιξη"
                val durStr = "${entry.durationDays(generatedAt)} ημ."
                val flowStr = entry.flowLevel.shortLabelGr

                val detailsParts = buildList {
                    if (entry.symptoms.isNotEmpty()) {
                        add(entry.symptoms.joinToString(", ") { it.labelGr })
                    }
                    entry.mood?.let { add("Διάθεση: ${it.labelGr}") }
                    if (entry.notes.isNotBlank()) add("Σημ.: ${entry.notes}")
                }
                val detailsText = if (detailsParts.isEmpty()) "—" else detailsParts.joinToString(" • ")

                val detailsLayout = buildStaticLayout(detailsText, bodyPaint, (colWidths[5] - 10f).toInt())
                val rowHeight = maxOf(22f, detailsLayout.height + 10f)

                ensureSpace(rowHeight + 4f) {
                    drawTableHeader(colWidths, headers)
                }

                val c = canvas ?: return
                if (index % 2 == 1) {
                    fillPaint.color = zebraBg
                    c.drawRect(MARGIN_H, cursorY, A4_WIDTH - MARGIN_H, cursorY + rowHeight, fillPaint)
                }
                c.drawRect(MARGIN_H, cursorY, A4_WIDTH - MARGIN_H, cursorY + rowHeight, strokePaint)

                var x = MARGIN_H
                val textBaseline = cursorY + 14f
                c.drawText(startStr, x + 5f, textBaseline, bodyBoldPaint)
                x += colWidths[0]
                c.drawText(endStr, x + 5f, textBaseline, bodyPaint)
                x += colWidths[1]
                c.drawText(durStr, x + 5f, textBaseline, bodyPaint)
                x += colWidths[2]
                c.drawText(cycleText, x + 5f, textBaseline, bodyPaint)
                x += colWidths[3]
                c.drawText(flowStr, x + 5f, textBaseline, bodyPaint)
                x += colWidths[4]

                c.save()
                c.translate(x + 5f, cursorY + 5f)
                detailsLayout.draw(c)
                c.restore()

                cursorY += rowHeight
            }
            cursorY += 18f
        }

        private fun drawTableHeader(colWidths: FloatArray, headers: List<String>) {
            val c = canvas ?: return
            val headerHeight = 22f
            fillPaint.color = accentColor
            c.drawRect(MARGIN_H, cursorY, A4_WIDTH - MARGIN_H, cursorY + headerHeight, fillPaint)
            var x = MARGIN_H
            headers.forEachIndexed { idx, title ->
                c.drawText(title, x + 5f, cursorY + 14f, tableHeaderTextPaint)
                x += colWidths[idx]
            }
            cursorY += headerHeight
        }

        private fun drawDailyLogsSection(dailyLogs: Map<LocalDate, DailyLog>) {
            val nonEmpty = dailyLogs.values.filter { !it.isEmpty }.sortedByDescending { it.date }
            if (nonEmpty.isEmpty()) return

            ensureSpace(44f)
            canvas?.drawText("Ημερήσιες Καταγραφές (${nonEmpty.size})", MARGIN_H, cursorY + 12f, sectionPaint)
            cursorY += 20f

            val maxPdfDailyLogs = 300
            nonEmpty.take(maxPdfDailyLogs).forEach { log ->
                val dateLabel = GreekDateFormatter.formatShortDate(log.date)
                val parts = buildList {
                    if (log.flowLevel != FlowLevel.NONE) add("Ροή: ${log.flowLevel.labelGr}")
                    if (log.symptoms.isNotEmpty()) {
                        add("Συμπτώματα: ${log.symptoms.joinToString(", ") { it.labelGr }}")
                    }
                    log.mood?.let { add("Διάθεση: ${it.labelGr}") }
                    if (log.notes.isNotBlank()) add("Σημ.: ${log.notes}")
                }
                val text = "$dateLabel — ${parts.joinToString(" • ")}"
                val layout = buildStaticLayout(text, bodyPaint, (CONTENT_WIDTH - 12f).toInt())
                val itemHeight = layout.height + 8f

                ensureSpace(itemHeight)
                val c = canvas ?: return
                c.save()
                c.translate(MARGIN_H + 6f, cursorY + 2f)
                layout.draw(c)
                c.restore()
                cursorY += itemHeight
                c.drawLine(MARGIN_H, cursorY - 2f, A4_WIDTH - MARGIN_H, cursorY - 2f, strokePaint)
            }
            if (nonEmpty.size > maxPdfDailyLogs) {
                ensureSpace(20f)
                canvas?.drawText(
                    "Εμφανίζονται οι $maxPdfDailyLogs πιο πρόσφατες από ${nonEmpty.size} ημερήσιες καταγραφές.",
                    MARGIN_H + 6f,
                    cursorY + 12f,
                    smallPaint
                )
                cursorY += 18f
            }
        }

        private fun buildStaticLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout {
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(40))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1.5f, 1.0f)
                .setIncludePad(false)
                .build()
        }
    }
}
