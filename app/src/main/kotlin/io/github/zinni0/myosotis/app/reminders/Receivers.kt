package io.github.zinni0.myosotis.app.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.zinni0.myosotis.app.reminderScheduling
import java.time.Instant

/** Ein Alarm ist fällig. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val data = intent.data ?: return
        val scheduledAt = Instant.ofEpochMilli(intent.getLongExtra(EXTRA_SCHEDULED_AT, 0))
        val scheduling = context.reminderScheduling()
        if (data.scheme == DIGEST_SCHEME) {
            scheduling.onDigestAlarm(scheduledAt, Instant.now())
        } else {
            scheduling.onAlarm(data.schemeSpecificPart, scheduledAt, Instant.now())
        }
    }
}

private val REPLAN_ACTIONS =
    setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
    )

/** Nach Neustart, Update oder Zeitumstellung sind die Alarme weg oder falsch. */
class ReplanReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action !in REPLAN_ACTIONS) return
        val rebooted = intent.action == Intent.ACTION_BOOT_COMPLETED
        context.reminderScheduling().replan(Instant.now(), rebooted)
    }
}
