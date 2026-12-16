package com.example.periodtracker.data.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class FlowLevel(val labelGr: String, val shortLabelGr: String) {
    NONE("Χωρίς ροή", "Καμία"),
    SPOTTING("Κηλίδες", "Κηλίδες"),
    LIGHT("Ελαφριά", "Ελαφριά"),
    MEDIUM("Μέτρια", "Μέτρια"),
    HEAVY("Έντονη", "Έντονη"),
    VERY_HEAVY("Πολύ έντονη", "Πολύ έντονη")
}

enum class Symptom(val labelGr: String) {
    CRAMPS("Κράμπες"),
    HEADACHE("Πονοκέφαλος"),
    FATIGUE("Κόπωση"),
    BLOATING("Φούσκωμα"),
    BREAST_TENDERNESS("Ευαισθησία στήθους"),
    BACK_PAIN("Πόνος μέσης"),
    ACNE("Ακμή"),
    NAUSEA("Ναυτία")
}

enum class Mood(val labelGr: String) {
    CALM("Ήρεμη"),
    HAPPY("Χαρούμενη"),
    IRRITABLE("Ευερέθιστη"),
    ANXIOUS("Αγχωμένη"),
    TIRED("Κουρασμένη"),
    SENSITIVE("Ευαίσθητη")
}

data class PeriodEntry(
    val id: Long = 0L,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val flowLevel: FlowLevel = FlowLevel.MEDIUM,
    val symptoms: Set<Symptom> = emptySet(),
    val mood: Mood? = null,
    val notes: String = ""
) {
    val isOngoing: Boolean
        get() = endDate == null

    fun durationDays(today: LocalDate = LocalDate.now()): Int {
        val effectiveEnd = endDate ?: if (!today.isBefore(startDate)) today else startDate
        return (ChronoUnit.DAYS.between(startDate, effectiveEnd).toInt() + 1).coerceAtLeast(1)
    }

    fun contains(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean {
        val effectiveEnd = endDate ?: if (!today.isBefore(startDate)) today else startDate
        return !date.isBefore(startDate) && !date.isAfter(effectiveEnd)
    }
}

data class DailyLog(
    val date: LocalDate,
    val flowLevel: FlowLevel = FlowLevel.NONE,
    val symptoms: Set<Symptom> = emptySet(),
    val mood: Mood? = null,
    val notes: String = ""
) {
    val isEmpty: Boolean
        get() = flowLevel == FlowLevel.NONE &&
            symptoms.isEmpty() &&
            mood == null &&
            notes.isBlank()
}

data class CycleSettings(
    val defaultCycleLengthDays: Int = 28,
    val defaultPeriodLengthDays: Int = 5,
    val showFertilityWindow: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderDaysBefore: Int = 2,
    val reminderHour: Int = 9
)
