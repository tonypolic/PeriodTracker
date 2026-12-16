package com.example.periodtracker.domain

import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.PeriodEntry
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

enum class CyclePhase(val labelGr: String, val descriptionGr: String) {
    MENSTRUATION("Έμμηνος ρύση", "Ημέρες περιόδου"),
    FOLLICULAR("Θυλακική φάση", "Μετά την περίοδο"),
    FERTILE("Γόνιμο παράθυρο", "Εκτιμώμενες γόνιμες ημέρες"),
    LUTEAL("Ωχρινική φάση", "Πριν την επόμενη περίοδο"),
    NO_DATA("Χωρίς καταχωρήσεις", "Καταχωρήστε την πρώτη σας περίοδο")
}

data class CycleSummary(
    val averageCycleLength: Int,
    val averagePeriodLength: Int,
    val activePeriod: PeriodEntry?,
    val latestPeriod: PeriodEntry?,
    val currentCycleDay: Int?,
    val daysUntilNextPeriod: Int?,
    val nextPredictedStart: LocalDate?,
    val nextPredictedEnd: LocalDate?,
    val ovulationDay: LocalDate?,
    val fertileWindowStart: LocalDate?,
    val fertileWindowEnd: LocalDate?,
    val cyclePhase: CyclePhase,
    val recordedCyclesCount: Int,
    val minCycleLength: Int?,
    val maxCycleLength: Int?,
    val cycleLengths: List<Int>
)

object CycleCalculator {

    private const val MIN_VALID_CYCLE_DAYS = 15
    private const val MAX_VALID_CYCLE_DAYS = 90
    private const val LUTEAL_PHASE_DAYS = 14

    fun calculateCycleLengths(periods: List<PeriodEntry>): List<Int> {
        if (periods.size < 2) return emptyList()
        val sorted = periods.sortedBy { it.startDate }
        val lengths = mutableListOf<Int>()
        for (i in 1 until sorted.size) {
            val days = ChronoUnit.DAYS.between(sorted[i - 1].startDate, sorted[i].startDate).toInt()
            if (days in MIN_VALID_CYCLE_DAYS..MAX_VALID_CYCLE_DAYS) {
                lengths.add(days)
            }
        }
        return lengths
    }

    fun calculatePeriodLengths(periods: List<PeriodEntry>): List<Int> {
        return periods.mapNotNull { entry ->
            val end = entry.endDate ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(entry.startDate, end).toInt() + 1
            days.takeIf { it in 1..20 }
        }
    }

    fun calculateSummary(
        periods: List<PeriodEntry>,
        settings: CycleSettings,
        today: LocalDate = LocalDate.now()
    ): CycleSummary {
        val sortedAsc = periods.sortedBy { it.startDate }
        val validCycleLengths = calculateCycleLengths(sortedAsc)
        val validPeriodLengths = calculatePeriodLengths(sortedAsc)

        val avgCycle = if (validCycleLengths.isNotEmpty()) {
            validCycleLengths.average().roundToInt().coerceIn(20, 60)
        } else {
            settings.defaultCycleLengthDays
        }

        val avgPeriod = if (validPeriodLengths.isNotEmpty()) {
            validPeriodLengths.average().roundToInt().coerceIn(2, 12)
        } else {
            settings.defaultPeriodLengthDays
        }

        val relevantPeriods = sortedAsc.filter { !it.startDate.isAfter(today) }
        val latestPeriod = relevantPeriods.lastOrNull() ?: sortedAsc.lastOrNull()
        val activePeriod = sortedAsc.lastOrNull { entry ->
            if (entry.endDate == null) {
                !entry.startDate.isAfter(today)
            } else {
                !today.isBefore(entry.startDate) && !today.isAfter(entry.endDate)
            }
        }

        if (latestPeriod == null) {
            return CycleSummary(
                averageCycleLength = avgCycle,
                averagePeriodLength = avgPeriod,
                activePeriod = null,
                latestPeriod = null,
                currentCycleDay = null,
                daysUntilNextPeriod = null,
                nextPredictedStart = null,
                nextPredictedEnd = null,
                ovulationDay = null,
                fertileWindowStart = null,
                fertileWindowEnd = null,
                cyclePhase = CyclePhase.NO_DATA,
                recordedCyclesCount = 0,
                minCycleLength = null,
                maxCycleLength = null,
                cycleLengths = emptyList()
            )
        }

        val currentCycleDay = if (!today.isBefore(latestPeriod.startDate)) {
            ChronoUnit.DAYS.between(latestPeriod.startDate, today).toInt() + 1
        } else {
            null
        }

        val nextStart = latestPeriod.startDate.plusDays(avgCycle.toLong())
        val nextEnd = nextStart.plusDays((avgPeriod - 1).toLong())
        val daysUntilNext = ChronoUnit.DAYS.between(today, nextStart).toInt()

        val ovulation = nextStart.minusDays(LUTEAL_PHASE_DAYS.toLong())
        val fertileStart = ovulation.minusDays(5)
        val fertileEnd = ovulation.plusDays(1)

        val phase = when {
            activePeriod != null -> CyclePhase.MENSTRUATION
            !today.isBefore(fertileStart) && !today.isAfter(fertileEnd) -> CyclePhase.FERTILE
            today.isAfter(fertileEnd) -> CyclePhase.LUTEAL
            currentCycleDay != null -> CyclePhase.FOLLICULAR
            else -> CyclePhase.NO_DATA
        }

        return CycleSummary(
            averageCycleLength = avgCycle,
            averagePeriodLength = avgPeriod,
            activePeriod = activePeriod,
            latestPeriod = latestPeriod,
            currentCycleDay = currentCycleDay,
            daysUntilNextPeriod = daysUntilNext,
            nextPredictedStart = nextStart,
            nextPredictedEnd = nextEnd,
            ovulationDay = ovulation,
            fertileWindowStart = fertileStart,
            fertileWindowEnd = fertileEnd,
            cyclePhase = phase,
            recordedCyclesCount = validCycleLengths.size,
            minCycleLength = validCycleLengths.minOrNull(),
            maxCycleLength = validCycleLengths.maxOrNull(),
            cycleLengths = validCycleLengths
        )
    }

    fun findPeriodForDate(
        date: LocalDate,
        periods: List<PeriodEntry>,
        today: LocalDate = LocalDate.now()
    ): PeriodEntry? {
        return periods.firstOrNull { entry ->
            if (entry.endDate == null) {
                !date.isBefore(entry.startDate) && !date.isAfter(today)
            } else {
                !date.isBefore(entry.startDate) && !date.isAfter(entry.endDate)
            }
        }
    }

    fun isDateInPredictedPeriod(date: LocalDate, summary: CycleSummary): Boolean {
        val start = summary.nextPredictedStart ?: return false
        val end = summary.nextPredictedEnd ?: return false
        return !date.isBefore(start) && !date.isAfter(end)
    }

    fun isDateInFertileWindow(
        date: LocalDate,
        summary: CycleSummary,
        settings: CycleSettings
    ): Boolean {
        if (!settings.showFertilityWindow) return false
        val start = summary.fertileWindowStart ?: return false
        val end = summary.fertileWindowEnd ?: return false
        return !date.isBefore(start) && !date.isAfter(end)
    }
}
