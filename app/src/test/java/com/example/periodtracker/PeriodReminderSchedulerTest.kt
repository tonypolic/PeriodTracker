package com.example.periodtracker

import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.notifications.PeriodReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PeriodReminderSchedulerTest {

    @Test
    fun `disabled reminder returns null plan`() {
        val periods = listOf(PeriodEntry(id = 1, startDate = LocalDate.of(2026, 12, 1)))
        val settings = CycleSettings(reminderEnabled = false)
        val summary = CycleCalculator.calculateSummary(periods, settings, LocalDate.of(2026, 12, 17))

        val plan = PeriodReminderScheduler.calculateNextReminderPlan(
            summary = summary,
            settings = settings,
            lastNotifiedPredictedStartIso = null,
            now = LocalDateTime.of(2026, 12, 17, 10, 0)
        )
        assertNull(plan)
    }

    @Test
    fun `future predicted start schedules daysBefore at configured hour`() {
        val periods = listOf(PeriodEntry(id = 1, startDate = LocalDate.of(2026, 12, 1)))
        val settings = CycleSettings(
            defaultCycleLengthDays = 28,
            reminderEnabled = true,
            reminderDaysBefore = 2,
            reminderHour = 9
        )
        // Predicted next start: 2026-12-29 -> 2 days before = 2026-12-27 09:00
        val summary = CycleCalculator.calculateSummary(periods, settings, LocalDate.of(2026, 12, 17))

        val plan = PeriodReminderScheduler.calculateNextReminderPlan(
            summary = summary,
            settings = settings,
            lastNotifiedPredictedStartIso = null,
            now = LocalDateTime.of(2026, 12, 17, 10, 0)
        )

        assertNotNull(plan)
        assertEquals(LocalDateTime.of(2026, 12, 27, 9, 0), plan?.triggerDateTime)
        assertEquals(LocalDate.of(2026, 12, 29), plan?.predictedStart)
    }

    @Test
    fun `already notified cycle returns null plan`() {
        val periods = listOf(PeriodEntry(id = 1, startDate = LocalDate.of(2026, 12, 1)))
        val settings = CycleSettings(
            defaultCycleLengthDays = 28,
            reminderEnabled = true,
            reminderDaysBefore = 2,
            reminderHour = 9
        )
        val summary = CycleCalculator.calculateSummary(periods, settings, LocalDate.of(2026, 12, 17))

        val plan = PeriodReminderScheduler.calculateNextReminderPlan(
            summary = summary,
            settings = settings,
            lastNotifiedPredictedStartIso = "2026-12-29",
            now = LocalDateTime.of(2026, 12, 28, 8, 0)
        )

        assertNull(plan)
    }

    @Test
    fun `inside reminder window after hour schedules next morning before predicted start`() {
        val periods = listOf(PeriodEntry(id = 1, startDate = LocalDate.of(2026, 12, 1)))
        val settings = CycleSettings(
            defaultCycleLengthDays = 28,
            reminderEnabled = true,
            reminderDaysBefore = 2,
            reminderHour = 9
        )
        val summary = CycleCalculator.calculateSummary(periods, settings, LocalDate.of(2026, 12, 27))

        // 2026-12-27 14:00 is after 09:00 on target date, so schedules 2026-12-28 09:00
        val plan = PeriodReminderScheduler.calculateNextReminderPlan(
            summary = summary,
            settings = settings,
            lastNotifiedPredictedStartIso = null,
            now = LocalDateTime.of(2026, 12, 27, 14, 0)
        )

        assertNotNull(plan)
        assertEquals(LocalDateTime.of(2026, 12, 28, 9, 0), plan?.triggerDateTime)
    }
}
