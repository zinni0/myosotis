package io.github.zinni0.myosotis.app.reminders

import io.github.zinni0.myosotis.app.StoreResult
import io.github.zinni0.myosotis.app.TaskRepository
import io.github.zinni0.myosotis.core.DayPlan
import io.github.zinni0.myosotis.core.Digest
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.dayPlan
import io.github.zinni0.myosotis.core.firstPossibleDayFrom
import io.github.zinni0.myosotis.core.isOpen
import io.github.zinni0.myosotis.core.nextReminder
import io.github.zinni0.myosotis.core.outsideQuietHours
import io.github.zinni0.myosotis.core.remindsIndividually
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Je Aufgabe höchstens ein Alarm. */
interface Alarms {
    fun set(
        taskId: String,
        at: Instant,
    )

    fun cancel(taskId: String)

    fun setDigest(at: Instant)
}

interface ReminderNotifications {
    fun show(task: Task)

    fun dismiss(taskId: String)

    fun showDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
    )

    /** Ersetzt eine noch sichtbare Sammelmeldung, ohne erneut auf sie aufmerksam zu machen. */
    fun updateDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
    )

    fun dismissDigest()
}

/** Schlüssel des Tagesplans im [ReminderMemory], Aufgaben haben UUIDs. */
private const val DIGEST = "digest"

/** Hält Alarme und Benachrichtigungen passend zu den gespeicherten Aufgaben. */
class ReminderScheduling(
    private val repository: TaskRepository,
    private val alarms: Alarms,
    private val notifications: ReminderNotifications,
    private val memory: ReminderMemory,
    private val zone: () -> ZoneId,
    private val digestTimes: () -> DigestTimes,
) {
    /**
     * Nach jeder Änderung, beim Öffnen und nach einem Neustart. Verpasstes wird einmal nachgeholt,
     * nach einem Neustart ([rebooted]) auch Gezeigtes, denn das ist dann verschwunden.
     */
    fun replan(
        now: Instant,
        rebooted: Boolean = false,
    ) {
        val tasks = tasks()
        if (tasks == null) {
            // Nach einem Neustart fehlt der Alarm. Der Merker bleibt, damit Verpasstes noch nachkommt.
            alarms.setDigest(digestTimes().nextAfter(now, zone()))
            return
        }
        replanDigest(tasks, now, rebooted)
        updateDigest(tasks, now)
        tasks.forEach { task ->
            val state = memory[task.id]
            val missed = state.next != null && state.next <= now
            // Ein aufgeschobenes Nachholen wartet bis zu seinem Zeitpunkt, der Merker bleibt.
            val waiting = state.catchUp && state.next != null && !missed
            val pending = state.catchUp || missed || (rebooted && state.shown)
            when {
                !task.wantsReminder -> plan(task, now, state.shown)
                waiting -> alarms.set(task.id, state.next)
                pending -> deliver(task, state, now)
                else -> plan(task, now, state.shown)
            }
        }
    }

    fun onDigestAlarm(
        scheduledAt: Instant,
        now: Instant,
    ) {
        val digest = digestTimes().digestAt(scheduledAt.atZone(zone()).toLocalTime())
        val tasks = tasks()
        if (digest != null && tasks != null) showDigest(digest, tasks, now)
        // Auch bei unlesbarer Datei, sonst reißt die Kette ab.
        planDigest(maxOf(now, scheduledAt))
    }

    fun onAlarm(
        taskId: String,
        scheduledAt: Instant,
        now: Instant,
    ) {
        val task = tasks()?.find { it.id == taskId } ?: return
        // Kommt der Alarm etwas zu früh, darf nicht derselbe Zeitpunkt erneut geplant werden.
        val time = maxOf(now, scheduledAt)
        val state = memory[taskId]
        if (task.wantsReminder) deliver(task, state, time) else plan(task, time, state.shown)
    }

    /** Die Aufgabe wurde geändert, Gezeigtes und Verpasstes sind damit überholt. */
    fun dismiss(taskId: String) {
        notifications.dismiss(taskId)
        memory.forget(taskId)
    }

    /** Bei unlesbarer Datei bleibt alles, wie es ist. */
    private fun tasks(): List<Task>? = (repository.read() as? StoreResult.Success)?.tasks

    /** Ein verpasster oder durch den Neustart verschwundener Plan kommt bis zur Nacht noch nach. */
    private fun replanDigest(
        tasks: List<Task>,
        now: Instant,
        rebooted: Boolean,
    ) {
        val next = memory[DIGEST].next
        val local = now.atZone(zone()).toLocalDateTime()
        val beforeNight = outsideQuietHours(local).toLocalDate() == local.toLocalDate()
        val digest = digestTimes().digestAt(local.toLocalTime())
        if ((rebooted || (next != null && next <= now)) && beforeNight && digest != null) {
            showDigest(digest, tasks, now)
        }
        planDigest(now)
    }

    private fun showDigest(
        digest: Digest,
        tasks: List<Task>,
        now: Instant,
    ) {
        val today = now.atZone(zone()).toLocalDate()
        val plan = tasks.dayPlan(today)
        if (plan.size == 0) notifications.dismissDigest() else notifications.showDigest(digest, plan, today)
    }

    private fun updateDigest(
        tasks: List<Task>,
        now: Instant,
    ) {
        val local = now.atZone(zone()).toLocalDateTime()
        // Vor dem ersten Plan des Tages kann nur noch der von gestern Abend sichtbar sein.
        val digest = digestTimes().digestAt(local.toLocalTime()) ?: Digest.EVENING
        val plan = tasks.dayPlan(local.toLocalDate())
        if (plan.size == 0) {
            notifications.dismissDigest()
        } else {
            notifications.updateDigest(digest, plan, local.toLocalDate())
        }
    }

    private fun planDigest(after: Instant) {
        val next = digestTimes().nextAfter(after, zone())
        alarms.setDigest(next)
        memory[DIGEST] = ReminderState(next)
    }

    /** Zeigt die Erinnerung, in der Ruhezeit und an unmöglichen Tagen wartet sie auf den nächsten Zeitpunkt. */
    private fun deliver(
        task: Task,
        state: ReminderState,
        now: Instant,
    ) {
        val time = now.atZone(zone()).toLocalDateTime()
        val allowed = task.allowedFrom(time)
        if (allowed == time) {
            notifications.show(task)
            plan(task, now, shown = true)
        } else {
            val at = allowed.atZone(zone()).toInstant()
            alarms.set(task.id, at)
            memory[task.id] = state.copy(next = at, catchUp = true)
        }
    }

    /** [time] selbst oder, an einem späteren Tag, dessen Uhrzeit aus `remindFrom`. */
    private fun Task.allowedFrom(time: LocalDateTime): LocalDateTime {
        val awake = outsideQuietHours(time)
        val day = firstPossibleDayFrom(awake.toLocalDate())
        if (day == awake.toLocalDate()) return awake
        val usual = outsideQuietHours(day.atTime(remindFrom.time ?: LocalTime.MIN))
        // Eine Uhrzeit am späten Abend fiele sonst auf den Folgetag.
        return if (usual.toLocalDate() == day) usual else outsideQuietHours(day.atStartOfDay())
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

    private val Task.wantsReminder: Boolean get() = isOpen && remindsIndividually
}
