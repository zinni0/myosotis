package io.github.zinni0.myosotis.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.time.Instant

internal const val EXTRA_SCHEDULED_AT = "scheduledAt"

/** Die Aufgabe steht in den Daten des Intents, so bekommt jede ihren eigenen Alarm. */
internal fun taskUri(taskId: String): Uri = Uri.fromParts("task", taskId, null)

/** Ab Android 12 können exakte Alarme verweigert sein. */
fun Context.canScheduleExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

class AndroidAlarms(
    private val context: Context,
) : Alarms {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun set(
        taskId: String,
        at: Instant,
    ) {
        val millis = at.toEpochMilli()
        val intent = operation(taskId, millis)
        if (context.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        }
    }

    override fun cancel(taskId: String) = manager.cancel(operation(taskId, 0))

    private fun operation(
        taskId: String,
        scheduledAt: Long,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java)
                .setData(taskUri(taskId))
                .putExtra(EXTRA_SCHEDULED_AT, scheduledAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
