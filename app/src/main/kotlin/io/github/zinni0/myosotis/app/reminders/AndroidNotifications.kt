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
import io.github.zinni0.myosotis.core.DayPlan
import io.github.zinni0.myosotis.core.Digest
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.daysOpen
import java.time.LocalDate

private const val CHANNEL = "reminders"

/** Die Aufgabe steckt im Tag, eine Nummer reicht deshalb. */
private const val NOTIFICATION_ID = 0

private const val DIGEST_TAG = "digest"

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

    override fun showDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
    ) {
        createChannel()
        manager.notify(DIGEST_TAG, NOTIFICATION_ID, buildDigest(digest, plan, today))
    }

    override fun updateDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
    ) {
        if (manager.activeNotifications.none { it.tag == DIGEST_TAG }) return
        val update = buildDigest(digest, plan, today, silent = true)
        manager.notify(DIGEST_TAG, NOTIFICATION_ID, update)
    }

    override fun dismissDigest() = manager.cancel(DIGEST_TAG, NOTIFICATION_ID)

    private fun buildDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
        silent: Boolean = false,
    ): Notification {
        val title = if (digest == Digest.MORNING) R.string.digest_morning else R.string.digest_evening
        val lines = digestLines(plan, context.getString(R.string.digest_rest)) { line(it, today) }
        return builder()
            .setOnlyAlertOnce(silent)
            .setContentTitle(context.getString(title, plan.size))
            .setContentText(lines.first())
            .setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n")))
            .build()
    }

    private fun line(
        task: Task,
        today: LocalDate,
    ): String {
        val days = task.daysOpen(today)
        if (days == 0) return "• ${task.title}"
        val open = context.resources.getQuantityString(R.plurals.open_since, days, days)
        return "• ${task.title} ($open)"
    }

    private fun builder(): Notification.Builder =
        Notification
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(openApp())
            .setAutoCancel(true)

    private fun createChannel() {
        val name = context.getString(R.string.reminder_channel)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun build(task: Task): Notification {
        val deadline = task.deadline?.let { context.getString(R.string.deadline_value, formatDue(it)) }
        return builder()
            .setContentTitle(task.title)
            .setContentText(deadline ?: task.notes.ifBlank { null })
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
