package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.Alarms
import io.github.zinni0.myosotis.app.reminders.ReminderMemory
import io.github.zinni0.myosotis.app.reminders.ReminderNotifications
import io.github.zinni0.myosotis.app.reminders.ReminderState
import io.github.zinni0.myosotis.core.DayPlan
import io.github.zinni0.myosotis.core.Digest
import io.github.zinni0.myosotis.core.Task
import java.time.Instant
import java.time.LocalDate

internal class FakeAlarms : Alarms {
    val set = mutableMapOf<String, Instant>()
    var digestAlarm: Instant? = null

    override fun setDigest(at: Instant) {
        digestAlarm = at
    }

    override fun set(
        taskId: String,
        at: Instant,
    ) {
        set[taskId] = at
    }

    override fun cancel(taskId: String) {
        set.remove(taskId)
    }
}

internal class FakeMemory : ReminderMemory {
    private val states = mutableMapOf<String, ReminderState>()

    override fun get(taskId: String) = states[taskId] ?: ReminderState()

    override fun set(
        taskId: String,
        state: ReminderState,
    ) {
        states[taskId] = state
    }

    override fun forget(taskId: String) {
        states.remove(taskId)
    }
}

internal class FakeNotifications : ReminderNotifications {
    val shown = mutableSetOf<String>()
    var digest: Pair<Digest, List<String>>? = null

    override fun showDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
    ) {
        this.digest = digest to (plan.highlighted + plan.rest).map { it.id }
    }

    override fun updateDigest(
        digest: Digest,
        plan: DayPlan,
        today: LocalDate,
    ) {
        if (this.digest != null) showDigest(digest, plan, today)
    }

    override fun dismissDigest() {
        digest = null
    }

    override fun show(task: Task) {
        shown += task.id
    }

    override fun dismiss(taskId: String) {
        shown -= taskId
    }
}
