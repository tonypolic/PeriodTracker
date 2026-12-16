package com.example.periodtracker

import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CyclePhase
import com.example.periodtracker.domain.GreekDateFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CycleCalculatorTest {

    @Test
    fun `empty periods returns NO_DATA and default averages`() {
        val settings = CycleSettings(defaultCycleLengthDays = 29, defaultPeriodLengthDays = 6)
        val summary = CycleCalculator.calculateSummary(
            periods = emptyList(),
            settings = settings,
            today = LocalDate.of(2026, 12, 17)
        )

        assertEquals(CyclePhase.NO_DATA, summary.cyclePhase)
        assertEquals(29, summary.averageCycleLength)
        assertEquals(6, summary.averagePeriodLength)
        assertNull(summary.currentCycleDay)
        assertNull(summary.nextPredictedStart)
    }

    @Test
    fun `ongoing period puts phase in MENSTRUATION and calculates duration`() {
        val today = LocalDate.of(2026, 12, 17)
        val periods = listOf(
            PeriodEntry(
                id = 1,
                startDate = LocalDate.of(2026, 12, 15),
                endDate = null,
                flowLevel = FlowLevel.MEDIUM
            )
        )

        val summary = CycleCalculator.calculateSummary(periods, CycleSettings(), today)

        assertEquals(CyclePhase.MENSTRUATION, summary.cyclePhase)
        assertEquals(3, summary.currentCycleDay)
        assertNotNull(summary.activePeriod)
        assertEquals(3, summary.activePeriod?.durationDays(today))
        assertEquals(LocalDate.of(2027, 1, 12), summary.nextPredictedStart)
    }

    @Test
    fun `multiple periods compute average cycle and period lengths`() {
        val today = LocalDate.of(2026, 12, 17)
        val periods = listOf(
            PeriodEntry(
                id = 1,
                startDate = LocalDate.of(2026, 10, 10),
                endDate = LocalDate.of(2026, 10, 14) // 5 days
            ),
            PeriodEntry(
                id = 2,
                startDate = LocalDate.of(2026, 11, 9), // +30 days
                endDate = LocalDate.of(2026, 11, 14) // 6 days
            ),
            PeriodEntry(
                id = 3,
                startDate = LocalDate.of(2026, 12, 7), // +28 days
                endDate = LocalDate.of(2026, 12, 10) // 4 days
            )
        )

        val summary = CycleCalculator.calculateSummary(periods, CycleSettings(), today)

        assertEquals(29, summary.averageCycleLength)
        assertEquals(5, summary.averagePeriodLength)
        assertEquals(28, summary.minCycleLength)
        assertEquals(30, summary.maxCycleLength)
        assertEquals(2, summary.recordedCyclesCount)
        assertEquals(11, summary.currentCycleDay)
        assertEquals(LocalDate.of(2027, 1, 5), summary.nextPredictedStart)
    }

    @Test
    fun `fertile window respects settings toggle`() {
        val today = LocalDate.of(2026, 12, 17)
        val periods = listOf(
            PeriodEntry(
                id = 1,
                startDate = LocalDate.of(2026, 12, 4),
                endDate = LocalDate.of(2026, 12, 8)
            )
        )
        val summary = CycleCalculator.calculateSummary(periods, CycleSettings(), today)
        // Next predicted: Jan 1, ovulation: Dec 18, fertile: Dec 13..Dec 19
        assertTrue(
            CycleCalculator.isDateInFertileWindow(
                LocalDate.of(2026, 12, 18),
                summary,
                CycleSettings(showFertilityWindow = true)
            )
        )
        assertFalse(
            CycleCalculator.isDateInFertileWindow(
                LocalDate.of(2026, 12, 18),
                summary,
                CycleSettings(showFertilityWindow = false)
            )
        )
    }

    @Test
    fun `greek formatter formats dates and ranges properly`() {
        val date = LocalDate.of(2026, 12, 17)
        assertEquals("Δεκέμβριος 2026", GreekDateFormatter.formatMonthYear(YearMonth.of(2026, 12)))
        assertEquals("17 Δεκ 2026", GreekDateFormatter.formatShortDate(date))
        assertEquals("Πέμπτη, 17 Δεκεμβρίου 2026", GreekDateFormatter.formatFullDate(date))
    }
}
