package com.example.periodtracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.periodtracker.data.local.PeriodDatabaseHelper
import java.time.LocalDate

class PeriodReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val dbHelper = PeriodDatabaseHelper(context.applicationContext)
        val settings = dbHelper.getSettings()
        val periods = dbHelper.getAllPeriods()

        when (intent.action) {
            PeriodReminderScheduler.ACTION_SHOW_REMINDER -> {
                if (!settings.reminderEnabled) return
                val predictedStartIso = intent.getStringExtra(PeriodReminderScheduler.EXTRA_PREDICTED_START)
                val predictedStart = predictedStartIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

                val shown = PeriodReminderScheduler.showReminderNotification(
                    context = context,
                    predictedStart = predictedStart
                )
                if (shown && predictedStartIso != null) {
                    dbHelper.setLastNotifiedPredictedStart(predictedStartIso)
                }
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                PeriodReminderScheduler.scheduleOrCancel(
                    context = context,
                    periods = periods,
                    settings = settings,
                    lastNotifiedPredictedStartIso = dbHelper.getLastNotifiedPredictedStart()
                )
            }
        }
    }
}
