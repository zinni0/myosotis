package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class RemindersTest {
    @Test
    fun `times in the quiet hours move to their end`() {
        mapOf(
            "2026-03-01T21:59" to "2026-03-01T21:59",
            "2026-03-01T22:00" to "2026-03-02T07:00",
            "2026-03-02T03:00" to "2026-03-02T07:00",
        ).forEach { (time, expected) ->
            assertEquals(LocalDateTime.parse(expected), outsideQuietHours(LocalDateTime.parse(time)))
        }
    }

    private val berlin = ZoneId.of("Europe/Berlin")

    private fun local(text: String) = LocalDateTime.parse(text).atZone(berlin).toInstant()

    /** Die ersten Erinnerungen ab [from], in Berliner Ortszeit. */
    private fun Task.reminders(
        from: String,
        count: Int,
    ): List<String> =
        generateSequence(nextReminder(local(from), berlin)) { nextReminder(it, berlin) }
            .take(count)
            .map { LocalDateTime.ofInstant(it, berlin).toString() }
            .toList()

    private fun must(
        remindFrom: DueDate = due("2026-03-01"),
        deadline: DueDate? = null,
    ) = task(remindFrom, deadline, Priority.MUST)

    @Test
    fun `only level five and fixed times remind individually`() {
        Priority.entries.filter { it != Priority.MUST }.forEach {
            assertNull(task(priority = it).nextReminder(local("2026-03-01T00:00"), berlin), it.name)
        }
    }

    @Test
    fun `level five reminds several times a day`() {
        assertEquals(
            listOf("2026-03-01T09:00", "2026-03-01T13:00", "2026-03-01T17:00", "2026-03-01T21:00", "2026-03-02T09:00"),
            must().reminders("2026-03-01T00:00", 5),
        )
    }

    @Test
    fun `level five reminds every two hours before the deadline and when overdue`() {
        val task = must(deadline = due("2026-03-10"))

        assertEquals(listOf("2026-03-09T08:00", "2026-03-09T10:00"), task.reminders("2026-03-08T21:00", 2))
        assertEquals(listOf("2026-04-01T08:00"), task.reminders("2026-04-01T00:00", 1))
    }

    @Test
    fun `the deadline time decides when the dense phase starts`() {
        val task = must(deadline = due("2026-03-10", "12:00"))

        assertEquals(
            listOf("2026-03-08T09:00", "2026-03-08T12:00", "2026-03-08T14:00"),
            task.reminders("2026-03-08T00:00", 3),
        )
    }

    @Test
    fun `a fixed time reminds once`() {
        val task = task(remindFrom = due("2026-03-01", "15:30"))

        assertEquals(listOf("2026-03-01T15:30"), task.reminders("2026-02-01T00:00", 2))
    }

    @Test
    fun `level five with a fixed time starts with it`() {
        assertEquals(
            listOf("2026-03-01T15:30", "2026-03-01T17:00"),
            must(due("2026-03-01", "15:30")).reminders("2026-02-01T00:00", 2),
        )
    }

    @Test
    fun `impossible days are skipped, also across the year`() {
        val mondays = setOf(DayOfWeek.MONDAY)
        val fixed = task(remindFrom = due("2026-12-31", "15:30")).copy(days = mondays)
        val must = must(due("2026-12-31")).copy(days = mondays)

        assertEquals(listOf("2027-01-04T15:30"), fixed.reminders("2026-12-01T00:00", 2))
        assertEquals(listOf("2027-01-04T21:00", "2027-01-11T09:00"), must.reminders("2027-01-04T17:00", 2))
    }

    @Test
    fun `remindFrom in the quiet hours moves to seven`() {
        val late = must(due("2026-03-01", "22:00"))
        val early = must(due("2026-03-01", "03:00"))

        assertEquals(listOf("2026-03-02T07:00", "2026-03-02T09:00"), late.reminders("2026-03-01T00:00", 2))
        assertEquals(listOf("2026-03-01T07:00"), early.reminders("2026-03-01T00:00", 1))
    }

    @Test
    fun `local time stays the same across clock changes`() {
        assertEquals(
            Instant.parse("2026-03-29T07:00:00Z"),
            must(due("2026-03-28")).nextReminder(local("2026-03-28T22:00"), berlin),
        )
        assertEquals(
            Instant.parse("2026-10-25T08:00:00Z"),
            must(due("2026-10-24")).nextReminder(local("2026-10-24T22:00"), berlin),
        )
    }

    @Test
    fun `done and deleted tasks do not remind`() {
        val now = Instant.parse("2026-03-01T00:00:00Z")

        assertNull(task().copy(doneAt = now).nextReminder(now, berlin))
        assertNull(task().copy(deletedAt = now).nextReminder(now, berlin))
    }
}
