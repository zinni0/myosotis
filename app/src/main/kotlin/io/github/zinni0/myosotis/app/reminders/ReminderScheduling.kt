package io.github.zinni0.myosotis.app.reminders

import io.github.zinni0.myosotis.app.StoreResult
import io.github.zinni0.myosotis.app.TaskRepository
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.nextReminder
import java.time.Instant
import java.time.ZoneId

/** Je Aufgabe höchstens ein Alarm. */
interface Alarms {
    fun set(
        taskId: String,
        at: Instant,
    )

    fun cancel(taskId: String)
}

interface ReminderNotifications {
    fun show(task: Task)

    fun dismiss(taskId: String)
}

/** Hält Alarme und Benachrichtigungen passend zu den gespeicherten Aufgaben. */
class ReminderScheduling(
    private val repository: TaskRepository,
    private val alarms: Alarms,
    private val notifications: ReminderNotifications,
    private val zone: () -> ZoneId,
) {
    /** Nach jeder Änderung, beim Öffnen und nach einem Neustart. */
    fun replan(now: Instant) {
        tasks()?.forEach { plan(it, now) }
    }

    fun onAlarm(
        taskId: String,
        scheduledAt: Instant,
        now: Instant,
    ) {
        val task = tasks()?.find { it.id == taskId } ?: return
        if (task.isOpen) notifications.show(task)
        // Kommt der Alarm etwas zu früh, darf nicht derselbe Zeitpunkt erneut geplant werden.
        plan(task, maxOf(now, scheduledAt))
    }

    fun dismiss(taskId: String) = notifications.dismiss(taskId)

    /** Bei unlesbarer Datei bleibt alles, wie es ist. */
    private fun tasks(): List<Task>? = (repository.read() as? StoreResult.Success)?.tasks

    private fun plan(
        task: Task,
        after: Instant,
    ) {
        val next = task.nextReminder(after, zone())
        if (next == null) alarms.cancel(task.id) else alarms.set(task.id, next)
        if (!task.isOpen) notifications.dismiss(task.id)
    }

    private val Task.isOpen: Boolean get() = !isDone && deletedAt == null
}
