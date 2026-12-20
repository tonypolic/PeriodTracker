package com.example.periodtracker.domain

import com.example.periodtracker.data.model.PeriodEntry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

object GreekDateFormatter {

    private val monthNamesNominative = listOf(
        "Ιανουάριος", "Φεβρουάριος", "Μάρτιος", "Απρίλιος",
        "Μάιος", "Ιούνιος", "Ιούλιος", "Αύγουστος",
        "Σεπτέμβριος", "Οκτώβριος", "Νοέμβριος", "Δεκέμβριος"
    )

    private val monthNamesGenitive = listOf(
        "Ιανουαρίου", "Φεβρουαρίου", "Μαρτίου", "Απριλίου",
        "Μαΐου", "Ιουνίου", "Ιουλίου", "Αυγούστου",
        "Σεπτεμβρίου", "Οκτωβρίου", "Νοεμβρίου", "Δεκεμβρίου"
    )

    private val monthNamesShort = listOf(
        "Ιαν", "Φεβ", "Μαρ", "Απρ", "Μαΐ", "Ιουν",
        "Ιουλ", "Αυγ", "Σεπ", "Οκτ", "Νοε", "Δεκ"
    )

    val weekdayShortLabels = listOf("Δε", "Τρ", "Τε", "Πε", "Πα", "Σα", "Κυ")

    fun formatMonthYear(yearMonth: YearMonth): String {
        return "${monthNamesNominative[yearMonth.monthValue - 1]} ${yearMonth.year}"
    }

    fun formatShortDate(date: LocalDate): String {
        return "${date.dayOfMonth} ${monthNamesShort[date.monthValue - 1]} ${date.year}"
    }

    fun formatDayMonth(date: LocalDate): String {
        return "${date.dayOfMonth} ${monthNamesGenitive[date.monthValue - 1]}"
    }

    fun formatFullDate(date: LocalDate): String {
        val dayName = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "Δευτέρα"
            DayOfWeek.TUESDAY -> "Τρίτη"
            DayOfWeek.WEDNESDAY -> "Τετάρτη"
            DayOfWeek.THURSDAY -> "Πέμπτη"
            DayOfWeek.FRIDAY -> "Παρασκευή"
            DayOfWeek.SATURDAY -> "Σάββατο"
            DayOfWeek.SUNDAY -> "Κυριακή"
        }
        return "$dayName, ${date.dayOfMonth} ${monthNamesGenitive[date.monthValue - 1]} ${date.year}"
    }

    fun formatPeriodRange(entry: PeriodEntry): String {
        val start = formatShortDate(entry.startDate)
        val end = entry.endDate?.let { formatShortDate(it) } ?: "Σε εξέλιξη"
        return "$start – $end"
    }

    fun buildExportSummary(
        periods: List<PeriodEntry>,
        summary: CycleSummary,
        rangeLabel: String? = null
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Ιστορικό Γυναικολογικής Περιόδου")
        sb.appendLine("================================")
        if (!rangeLabel.isNullOrBlank()) {
            sb.appendLine("Εύρος αναφοράς: $rangeLabel")
        }
        sb.appendLine("Μέση διάρκεια κύκλου: ${summary.averageCycleLength} ημέρες")
        sb.appendLine("Μέση διάρκεια περιόδου: ${summary.averagePeriodLength} ημέρες")
        summary.nextPredictedStart?.let {
            sb.appendLine("Εκτιμώμενη επόμενη περίοδος: ${formatShortDate(it)}")
        }
        sb.appendLine()
        sb.appendLine("Καταχωρήσεις (${periods.size}):")
        if (periods.isEmpty()) {
            sb.appendLine("Δεν υπάρχουν καταχωρημένες περίοδοι.")
        } else {
            periods.sortedByDescending { it.startDate }.forEachIndexed { index, entry ->
                sb.appendLine("${index + 1}. ${formatPeriodRange(entry)} (${entry.durationDays()} ημ.)")
                sb.appendLine("   Ροή: ${entry.flowLevel.labelGr}")
                if (entry.symptoms.isNotEmpty()) {
                    sb.appendLine("   Συμπτώματα: ${entry.symptoms.joinToString(", ") { it.labelGr }}")
                }
                entry.mood?.let {
                    sb.appendLine("   Διάθεση: ${it.labelGr}")
                }
                if (entry.notes.isNotBlank()) {
                    sb.appendLine("   Σημειώσεις: ${entry.notes}")
                }
            }
        }
        return sb.toString()
    }
}
