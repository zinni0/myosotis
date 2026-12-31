package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class RemindersTest {
    @Test
    fun `times in the quiet hours move to their end`() {
        mapOf(
            "2026-03-01T21:59" to "2026-03-01T21:59",
            "2026-03-01T22:00" to "2026-03-02T08:00",
            "2026-03-02T03:00" to "2026-03-02T08:00",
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

    @Test
    fun `low priority reminds every third day`() {
        assertEquals(
            listOf("2026-03-01T09:00", "2026-03-04T09:00", "2026-03-07T09:00"),
            task(priority = Priority.LATER).reminders("2026-02-01T00:00", 3),
        )
    }

    @Test
    fun `medium priority reminds daily`() {
        assertEquals(
            listOf("2026-03-05T09:00", "2026-03-06T09:00"),
            task().reminders("2026-03-04T09:00", 2),
        )
    }

    @Test
    fun `high priority reminds several times a day`() {
        assertEquals(
            listOf("2026-03-01T09:00", "2026-03-01T13:00", "2026-03-01T17:00", "2026-03-01T21:00", "2026-03-02T09:00"),
            task(priority = Priority.MUST).reminders("2026-03-01T00:00", 5),
        )
    }

    @Test
    fun `reminders get denser on the last two days and stay so when overdue`() {
        val task = task(deadline = due("2026-03-10"))

        assertEquals(
            listOf("2026-03-08T09:00", "2026-03-09T09:00", "2026-03-09T17:00", "2026-03-10T09:00"),
            task.reminders("2026-03-08T00:00", 4),
        )
        assertEquals(listOf("2026-04-01T09:00", "2026-04-01T17:00"), task.reminders("2026-04-01T00:00", 2))
    }

    @Test
    fun `low priority reminds daily before the deadline`() {
        val task = task(deadline = due("2026-03-10"), priority = Priority.LATER)

        assertEquals(
            listOf("2026-03-07T09:00", "2026-03-09T09:00", "2026-03-10T09:00", "2026-03-11T09:00"),
            task.reminders("2026-03-05T00:00", 4),
        )
    }

    @Test
    fun `high priority reminds every two hours before the deadline`() {
        val task = task(deadline = due("2026-03-10"), priority = Priority.MUST)

        assertEquals(
            listOf("2026-03-09T08:00", "2026-03-09T10:00"),
            task.reminders("2026-03-08T21:00", 2),
        )
    }

    @Test
    fun `the deadline time decides when the dense phase starts`() {
        val task = task(deadline = due("2026-03-10", "12:00"))

        assertEquals(
            listOf("2026-03-08T09:00", "2026-03-08T17:00", "2026-03-09T09:00"),
            task.reminders("2026-03-08T00:00", 3),
        )
    }

    @Test
    fun `a remindFrom time is the first reminder`() {
        val task = task(remindFrom = due("2026-03-01", "15:30"))

        assertEquals(listOf("2026-03-01T15:30", "2026-03-02T09:00"), task.reminders("2026-02-01T00:00", 2))
    }

    @Test
    fun `remindFrom in the quiet hours moves to eight`() {
        val late = task(remindFrom = due("2026-03-01", "22:00"))
        val early = task(remindFrom = due("2026-03-01", "03:00"))

        assertEquals(listOf("2026-03-02T08:00", "2026-03-02T09:00"), late.reminders("2026-03-01T00:00", 2))
        assertEquals(listOf("2026-03-01T08:00"), early.reminders("2026-03-01T00:00", 1))
    }

    @Test
    fun `local time stays the same across clock changes`() {
        val spring = task(remindFrom = due("2026-03-28"))
        val autumn = task(remindFrom = due("2026-10-24"))

        assertEquals(listOf("2026-03-28T09:00", "2026-03-29T09:00"), spring.reminders("2026-03-28T00:00", 2))
        assertEquals(listOf("2026-10-24T09:00", "2026-10-25T09:00"), autumn.reminders("2026-10-24T00:00", 2))
        assertEquals(
            Instant.parse("2026-03-29T07:00:00Z"),
            spring.nextReminder(Instant.parse("2026-03-28T08:00:00Z"), berlin),
        )
    }

    @Test
    fun `done and deleted tasks do not remind`() {
        val now = Instant.parse("2026-03-01T00:00:00Z")

        assertNull(task().copy(doneAt = now).nextReminder(now, berlin))
        assertNull(task().copy(deletedAt = now).nextReminder(now, berlin))
    }
}
