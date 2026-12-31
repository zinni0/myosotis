package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.TaskStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import kotlin.io.path.writeText

class ReminderSchedulingTest {
    @TempDir
    lateinit var directory: Path

    private val alarms = FakeAlarms()
    private val notifications = FakeNotifications()
    private val file get() = directory.resolve("tasks.json")
    private val scheduling get() =
        ReminderScheduling(TaskRepository(TaskStore(file)), alarms, notifications, { ZONE })

    /** Mittlere Priorität erinnert täglich um 9 Uhr. */
    private val tomorrow = Instant.parse("2026-03-03T09:00:00Z")

    private fun store(vararg tasks: Task) = TaskStore(file).save(tasks.toList())

    @Test
    fun `open tasks get an alarm, done and deleted ones lose it`() {
        store(task(), task(id = "done").copy(doneAt = NOW), task(id = "gone").copy(deletedAt = NOW))
        alarms.set("done", NOW)
        alarms.set("gone", NOW)
        notifications.show(task(id = "done"))

        scheduling.replan(NOW)

        assertEquals(mapOf("1" to tomorrow), alarms.set)
        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `an alarm notifies and plans the next one`() {
        store(task())

        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(setOf("1"), notifications.shown)
        assertEquals(mapOf("1" to tomorrow), alarms.set)
    }

    @Test
    fun `an early alarm is not planned again`() {
        store(task())

        scheduling.onAlarm("1", tomorrow, tomorrow.minusSeconds(1))

        assertEquals(mapOf("1" to tomorrow.plusSeconds(86_400)), alarms.set)
    }

    @Test
    fun `an alarm for a deleted task stays silent`() {
        store(task().copy(deletedAt = NOW))

        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(emptySet<String>(), notifications.shown)
        assertEquals(emptyMap<String, Instant>(), alarms.set)
    }

    @Test
    fun `an unreadable file changes nothing`() {
        file.writeText("kaputt")
        alarms.set("1", tomorrow)

        scheduling.replan(NOW)
        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(mapOf("1" to tomorrow), alarms.set)
        assertEquals(emptySet<String>(), notifications.shown)
    }
}
