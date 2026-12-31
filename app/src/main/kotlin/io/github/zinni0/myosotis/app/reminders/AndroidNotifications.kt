package io.github.zinni0.myosotis.app.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.zinni0.myosotis.app.MainActivity
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.format.formatDue
import io.github.zinni0.myosotis.core.Task

private const val CHANNEL = "reminders"

/** Die Aufgabe steckt im Tag, eine Nummer reicht deshalb. */
private const val NOTIFICATION_ID = 0

class AndroidNotifications(
    private val context: Context,
) : ReminderNotifications {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Ohne Berechtigung verwirft Android die Benachrichtigung, die App zeigt dann einen Hinweis. */
    override fun show(task: Task) {
        createChannel()
        manager.notify(task.id, NOTIFICATION_ID, build(task))
    }

    override fun dismiss(taskId: String) = manager.cancel(taskId, NOTIFICATION_ID)

    private fun createChannel() {
        val name = context.getString(R.string.reminder_channel)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun build(task: Task): Notification {
        val deadline = task.deadline?.let { context.getString(R.string.deadline_value, formatDue(it)) }
        return Notification
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(deadline ?: task.notes.ifBlank { null })
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
    }

    private fun openApp(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
}
