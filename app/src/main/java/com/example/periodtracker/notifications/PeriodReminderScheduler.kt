package com.example.periodtracker.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.periodtracker.MainActivity
import com.example.periodtracker.R
import com.example.periodtracker.data.model.CycleSettings
import com.example.periodtracker.data.model.PeriodEntry
import com.example.periodtracker.domain.CycleCalculator
import com.example.periodtracker.domain.CycleSummary
import com.example.periodtracker.domain.GreekDateFormatter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ReminderPlan(
    val triggerDateTime: LocalDateTime,
    val predictedStart: LocalDate
)

object PeriodReminderScheduler {

    const val CHANNEL_ID = "period_reminders"
    const val ACTION_SHOW_REMINDER = "com.example.periodtracker.ACTION_SHOW_REMINDER"
    const val EXTRA_PREDICTED_START = "extra_predicted_start"

    private const val REMINDER_REQUEST_CODE = 1001
    private const val NOTIFICATION_ID = 2001

    fun calculateNextReminderPlan(
        summary: CycleSummary,
        settings: CycleSettings,
        lastNotifiedPredictedStartIso: String?,
        now: LocalDateTime = LocalDateTime.now()
    ): ReminderPlan? {
        if (!settings.reminderEnabled) return null
        val predictedStart = summary.nextPredictedStart ?: return null
        if (lastNotifiedPredictedStartIso == predictedStart.toString()) return null

        val safeDaysBefore = settings.reminderDaysBefore.coerceIn(1, 7)
        val safeHour = settings.reminderHour.coerceIn(6, 22)

        val targetDate = predictedStart.minusDays(safeDaysBefore.toLong())
        val preferredDateTime = targetDate.atTime(safeHour, 0)

        if (!preferredDateTime.isBefore(now)) {
            return ReminderPlan(
                triggerDateTime = preferredDateTime,
                predictedStart = predictedStart
            )
        }

        val today = now.toLocalDate()
        if (today.isBefore(predictedStart)) {
            val tomorrowMorning = today.plusDays(1).atTime(safeHour, 0)
            if (!tomorrowMorning.toLocalDate().isAfter(predictedStart)) {
                return ReminderPlan(
                    triggerDateTime = tomorrowMorning,
                    predictedStart = predictedStart
                )
            }
        }
        return null
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Υπενθυμίσεις περιόδου",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Ειδοποιήσεις λίγες ημέρες πριν την εκτιμώμενη έναρξη περιόδου"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleOrCancel(
        context: Context,
        periods: List<PeriodEntry>,
        settings: CycleSettings,
        lastNotifiedPredictedStartIso: String?,
        now: LocalDateTime = LocalDateTime.now()
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return

        val summary = CycleCalculator.calculateSummary(periods, settings, now.toLocalDate())
        val plan = calculateNextReminderPlan(
            summary = summary,
            settings = settings,
            lastNotifiedPredictedStartIso = lastNotifiedPredictedStartIso,
            now = now
        )

        val cancelIntent = buildAlarmPendingIntent(appContext, predictedStart = null)
        alarmManager.cancel(cancelIntent)

        if (plan == null) return

        ensureNotificationChannel(appContext)
        val triggerMillis = plan.triggerDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val alarmIntent = buildAlarmPendingIntent(appContext, plan.predictedStart)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerMillis,
            alarmIntent
        )
    }

    @SuppressLint("MissingPermission")
    fun showReminderNotification(
        context: Context,
        predictedStart: LocalDate?,
        isTest: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        if (!hasNotificationPermission(appContext)) return false

        val contentIntent = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTest) {
            "Δοκιμαστική υπενθύμιση"
        } else {
            "Υπενθύμιση περιόδου"
        }

        val body = when {
            isTest -> "Οι ειδοποιήσεις υπενθύμισης πριν την επόμενη περίοδο είναι ενεργές."
            predictedStart == null -> "Η επόμενη περίοδός σας πλησιάζει."
            else -> {
                val daysRemaining = ChronoUnit.DAYS.between(LocalDate.now(), predictedStart).toInt()
                val formatted = GreekDateFormatter.formatDayMonth(predictedStart)
                when {
                    daysRemaining <= 0 -> "Η επόμενη περίοδός σας αναμένεται σήμερα ($formatted)."
                    daysRemaining == 1 -> "Η επόμενη περίοδός σας αναμένεται αύριο ($formatted)."
                    else -> "Η επόμενη περίοδός σας αναμένεται σε $daysRemaining ημέρες ($formatted)."
                }
            }
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_drop)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        predictedStart: LocalDate?
    ): PendingIntent {
        val intent = Intent(context, PeriodReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
            if (predictedStart != null) {
                putExtra(EXTRA_PREDICTED_START, predictedStart.toString())
            }
        }
        return PendingIntent.getBroadcast(
            context,
            REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
