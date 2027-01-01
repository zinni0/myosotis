package io.github.zinni0.myosotis.app.reminders

import io.github.zinni0.myosotis.app.StoreResult
import io.github.zinni0.myosotis.app.TaskRepository
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.nextReminder
import io.github.zinni0.myosotis.core.outsideQuietHours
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
    private val memory: ReminderMemory,
    private val zone: () -> ZoneId,
) {
    /**
     * Nach jeder Änderung, beim Öffnen und nach einem Neustart. Verpasstes wird einmal nachgeholt,
     * nach einem Neustart ([rebooted]) auch Gezeigtes, denn das ist dann verschwunden.
     */
    fun replan(
        now: Instant,
        rebooted: Boolean = false,
    ) {
        tasks()?.forEach { task ->
            val state = memory[task.id]
            val missed = state.next != null && state.next <= now
            val pending = state.catchUp || missed || (rebooted && state.shown)
            if (pending && task.isOpen) catchUp(task, state, now) else plan(task, now, state.shown)
        }
    }

    fun onAlarm(
        taskId: String,
        scheduledAt: Instant,
        now: Instant,
    ) {
        val task = tasks()?.find { it.id == taskId } ?: return
        if (task.isOpen) notifications.show(task)
        // Kommt der Alarm etwas zu früh, darf nicht derselbe Zeitpunkt erneut geplant werden.
        plan(task, maxOf(now, scheduledAt), shown = true)
    }

    /** Die Aufgabe wurde geändert, Gezeigtes und Verpasstes sind damit überholt. */
    fun dismiss(taskId: String) {
        notifications.dismiss(taskId)
        memory.forget(taskId)
    }

    /** Bei unlesbarer Datei bleibt alles, wie es ist. */
    private fun tasks(): List<Task>? = (repository.read() as? StoreResult.Success)?.tasks

    /** In der Ruhezeit wartet das Nachholen auf deren Ende. */
    private fun catchUp(
        task: Task,
        state: ReminderState,
        now: Instant,
    ) {
        val time = now.atZone(zone()).toLocalDateTime()
        val allowed = outsideQuietHours(time)
        if (allowed == time) {
            notifications.show(task)
            plan(task, now, shown = true)
        } else {
            val at = allowed.atZone(zone()).toInstant()
            alarms.set(task.id, at)
            memory[task.id] = state.copy(next = at, catchUp = true)
        }
    }

    private fun plan(
        task: Task,
        after: Instant,
        shown: Boolean,
    ) {
        val next = task.nextReminder(after, zone())
        if (next == null) alarms.cancel(task.id) else alarms.set(task.id, next)
        if (task.isOpen) {
            memory[task.id] = ReminderState(next, shown = shown)
        } else {
            dismiss(task.id)
        }
    }

    private val Task.isOpen: Boolean get() = !isDone && deletedAt == null
}
