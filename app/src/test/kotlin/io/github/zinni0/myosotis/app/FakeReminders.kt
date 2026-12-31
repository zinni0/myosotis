package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.Alarms
import io.github.zinni0.myosotis.app.reminders.ReminderMemory
import io.github.zinni0.myosotis.app.reminders.ReminderNotifications
import io.github.zinni0.myosotis.app.reminders.ReminderState
import io.github.zinni0.myosotis.core.Task
import java.time.Instant

internal class FakeAlarms : Alarms {
    val set = mutableMapOf<String, Instant>()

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

    override fun show(task: Task) {
        shown += task.id
    }

    override fun dismiss(taskId: String) {
        shown -= taskId
    }
}
