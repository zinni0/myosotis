package io.github.zinni0.myosotis.app.reminders

import io.github.zinni0.myosotis.app.StoreResult
import io.github.zinni0.myosotis.app.TaskRepository
import io.github.zinni0.myosotis.core.DayPlan
import io.github.zinni0.myosotis.core.Digest
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.dayPlan
import io.github.zinni0.myosotis.core.isOpen
import io.github.zinni0.myosotis.core.isPossibleOn
import io.github.zinni0.myosotis.core.nextReminder
import io.github.zinni0.myosotis.core.outsideQuietHours
import io.github.zinni0.myosotis.core.remindsIndividually
import java.time.Instant
import java.time.LocalDate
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
        val tasks = tasks() ?: return
        replanDigest(tasks, now, rebooted)
        tasks.forEach { task ->
            val state = memory[task.id]
            val missed = state.next != null && state.next <= now
            val pending = state.catchUp || missed || (rebooted && state.shown)
            if (pending && task.mayNotify(now)) catchUp(task, state, now) else plan(task, now, state.shown)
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
        if (task.mayNotify(now)) notifications.show(task)
        // Kommt der Alarm etwas zu früh, darf nicht derselbe Zeitpunkt erneut geplant werden.
        plan(task, maxOf(now, scheduledAt), shown = true)
    }

    /** Die Aufgabe wurde geändert, Gezeigtes und Verpasstes sind damit überholt. */
    fun dismiss(taskId: String) {
        notifications.dismissDigest()
        forget(taskId)
    }

    private fun forget(taskId: String) {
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

    private fun planDigest(after: Instant) {
        val next = digestTimes().nextAfter(after, zone())
        alarms.setDigest(next)
        memory[DIGEST] = ReminderState(next)
    }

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
            forget(task.id)
        }
    }

    private fun Task.mayNotify(now: Instant): Boolean =
        isOpen && remindsIndividually && isPossibleOn(now.atZone(zone()).toLocalDate())
}
