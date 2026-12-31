package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.app.reminders.ReminderState
import io.github.zinni0.myosotis.core.Digest
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.TaskStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.DayOfWeek
import java.time.Instant
import kotlin.io.path.writeText

class ReminderSchedulingTest {
    @TempDir
    lateinit var directory: Path

    private val alarms = FakeAlarms()
    private val notifications = FakeNotifications()
    private val memory = FakeMemory()
    private val file get() = directory.resolve("tasks.json")
    private val scheduling get() =
        ReminderScheduling(TaskRepository(TaskStore(file)), alarms, notifications, memory, { ZONE }) { DigestTimes() }

    /** Stufe 5 erinnert um 9, 13, 17 und 21 Uhr, [NOW] ist 12 Uhr. */
    private val next = Instant.parse("2026-03-02T13:00:00Z")
    private val afterNext = Instant.parse("2026-03-02T17:00:00Z")

    private fun must(id: String = "1") = task(id, priority = Priority.MUST)

    private fun store(vararg tasks: Task) = TaskStore(file).save(tasks.toList())

    @Test
    fun `open tasks get an alarm, done and deleted ones lose it`() {
        store(must(), must("done").copy(doneAt = NOW), must("gone").copy(deletedAt = NOW))
        alarms.set("done", NOW)
        alarms.set("gone", NOW)
        notifications.show(task(id = "done"))

        scheduling.replan(NOW)

        assertEquals(mapOf("1" to next), alarms.set)
        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `an alarm notifies and plans the next one`() {
        store(must())

        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(setOf("1"), notifications.shown)
        assertEquals(mapOf("1" to next), alarms.set)
    }

    @Test
    fun `an early alarm is not planned again`() {
        store(must())

        scheduling.onAlarm("1", next, next.minusSeconds(1))

        assertEquals(mapOf("1" to afterNext), alarms.set)
    }

    @Test
    fun `an alarm for a deleted task stays silent`() {
        store(must().copy(deletedAt = NOW))

        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(emptySet<String>(), notifications.shown)
        assertEquals(emptyMap<String, Instant>(), alarms.set)
    }

    @Test
    fun `a missed reminder is made up once`() {
        store(must())
        scheduling.replan(NOW)
        val later = next.plusSeconds(3600)

        scheduling.replan(later)
        assertEquals(setOf("1"), notifications.shown)
        assertEquals(mapOf("1" to afterNext), alarms.set)

        notifications.dismiss("1")
        scheduling.replan(later)
        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `a shown reminder returns after a reboot only`() {
        store(must())
        scheduling.onAlarm("1", NOW, NOW)
        notifications.dismiss("1")

        scheduling.replan(NOW)
        assertEquals(emptySet<String>(), notifications.shown)

        scheduling.replan(NOW, rebooted = true)
        assertEquals(setOf("1"), notifications.shown)
    }

    @Test
    fun `nothing is made up for a new or changed task`() {
        store(must())
        scheduling.replan(NOW)
        scheduling.dismiss("1")

        scheduling.replan(next.plusSeconds(3600), rebooted = true)

        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `making up waits until the quiet hours are over`() {
        store(must())
        scheduling.replan(NOW)
        val night = Instant.parse("2026-03-03T23:00:00Z")
        val morning = Instant.parse("2026-03-04T07:00:00Z")

        scheduling.replan(night, rebooted = true)
        scheduling.replan(night.plusSeconds(60))
        assertEquals(emptySet<String>(), notifications.shown)
        assertEquals(mapOf("1" to morning), alarms.set)

        scheduling.onAlarm("1", morning, morning)
        assertEquals(setOf("1"), notifications.shown)
    }

    @Test
    fun `the stored state survives encoding`() {
        listOf(ReminderState(), ReminderState(NOW, catchUp = true, shown = true)).forEach {
            assertEquals(it, ReminderState.decode(it.encode()))
        }
        assertEquals(ReminderState(), ReminderState.decode("kaputt"))
    }

    /** Der 2. März 2026 ist ein Montag, die Aufgabe meldet sich nur montags um 15 Uhr. */
    private fun mondays() = task(remindFrom = due("2026-03-02", "15:00")).copy(days = setOf(DayOfWeek.MONDAY))

    private val nextMonday = Instant.parse("2026-03-09T15:00:00Z")

    @Test
    fun `a missed time waits for the next possible day`() {
        store(mondays())
        scheduling.replan(NOW)
        val tuesday = Instant.parse("2026-03-03T10:00:00Z")

        scheduling.replan(tuesday)
        scheduling.replan(tuesday.plusSeconds(60))
        assertEquals(emptySet<String>(), notifications.shown)
        assertEquals(mapOf("1" to nextMonday), alarms.set)

        scheduling.onAlarm("1", nextMonday, nextMonday)
        assertEquals(setOf("1"), notifications.shown)
    }

    @Test
    fun `a missed time is not made up before its time on the next possible day`() {
        store(mondays())
        scheduling.replan(NOW)
        scheduling.replan(Instant.parse("2026-03-03T10:00:00Z"))
        alarms.cancel("1")

        scheduling.replan(Instant.parse("2026-03-09T10:00:00Z"), rebooted = true)

        assertEquals(emptySet<String>(), notifications.shown)
        assertEquals(mapOf("1" to nextMonday), alarms.set)
    }

    @Test
    fun `an alarm that arrives on an impossible day is kept`() {
        store(mondays())

        scheduling.onAlarm("1", Instant.parse("2026-03-02T15:00:00Z"), Instant.parse("2026-03-03T08:00:00Z"))

        assertEquals(emptySet<String>(), notifications.shown)
        assertEquals(mapOf("1" to nextMonday), alarms.set)
    }

    private val evening = Instant.parse("2026-03-02T18:00:00Z")

    @Test
    fun `the next digest is planned`() {
        store(task())

        scheduling.replan(NOW)

        assertEquals(evening, alarms.digestAlarm)
        assertEquals(null, notifications.digest)
        assertEquals(emptyMap<String, Instant>(), alarms.set)
    }

    @Test
    fun `the digest lists what is still open`() {
        store(task(), task("done").copy(doneAt = NOW))

        scheduling.onDigestAlarm(evening, evening)

        assertEquals(Digest.EVENING to listOf("1"), notifications.digest)
        assertEquals(Instant.parse("2026-03-03T07:00:00Z"), alarms.digestAlarm)
    }

    @Test
    fun `without open tasks there is no digest`() {
        store(task().copy(doneAt = NOW))

        scheduling.onDigestAlarm(evening, evening)

        assertEquals(null, notifications.digest)
    }

    @Test
    fun `a missed digest is made up before the night`() {
        store(task())
        scheduling.replan(NOW)

        scheduling.replan(evening.plusSeconds(60))

        assertEquals(Digest.EVENING, notifications.digest?.first)
    }

    @Test
    fun `a change updates the visible digest with what is left`() {
        store(task(), task("2"))
        scheduling.onDigestAlarm(evening, evening)

        store(task().copy(doneAt = NOW), task("2"))
        scheduling.dismiss("1")
        scheduling.replan(evening.plusSeconds(60))
        assertEquals(Digest.EVENING to listOf("2"), notifications.digest)

        store(task().copy(doneAt = NOW), task("2").copy(doneAt = NOW))
        scheduling.replan(evening.plusSeconds(120))
        assertEquals(null, notifications.digest)
    }

    @Test
    fun `a change does not bring up a digest`() {
        store(task())

        scheduling.replan(NOW)

        assertEquals(null, notifications.digest)
    }

    @Test
    fun `no digest is made up during the night`() {
        store(task())
        scheduling.replan(NOW)

        scheduling.replan(Instant.parse("2026-03-02T22:30:00Z"), rebooted = true)

        assertEquals(null, notifications.digest)
    }

    @Test
    fun `an unreadable file does not end the digest alarms`() {
        file.writeText("kaputt")

        scheduling.onDigestAlarm(evening, evening)

        assertEquals(Instant.parse("2026-03-03T07:00:00Z"), alarms.digestAlarm)
    }

    @Test
    fun `the digest is planned after a reboot with an unreadable file`() {
        file.writeText("kaputt")

        scheduling.replan(NOW, rebooted = true)

        assertEquals(evening, alarms.digestAlarm)
    }

    @Test
    fun `an alarm of a task that no longer reminds individually stays silent`() {
        store(task())

        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `an unreadable file changes nothing`() {
        file.writeText("kaputt")
        alarms.set("1", next)

        scheduling.replan(NOW)
        scheduling.onAlarm("1", NOW, NOW)

        assertEquals(mapOf("1" to next), alarms.set)
        assertEquals(emptySet<String>(), notifications.shown)
    }
}
