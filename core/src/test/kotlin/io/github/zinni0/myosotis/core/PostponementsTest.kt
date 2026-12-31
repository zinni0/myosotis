package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset

class PostponementsTest {
    private val now = Instant.parse("2026-03-02T10:00:00Z")
    private val before = task(deadline = due("2026-03-10"))

    @Test
    fun `moving a date back is recorded`() {
        val after = before.reschedule(now, deadline = due("2026-03-12"))

        assertEquals(due("2026-03-12"), after.deadline)
        assertEquals(now, after.updatedAt)
        assertEquals(
            listOf(Postponement(now, PostponedField.DEADLINE, due("2026-03-10"), due("2026-03-12"))),
            after.postponements,
        )
    }

    @Test
    fun `moving both dates back counts once`() {
        val after = before.reschedule(now, remindFrom = due("2026-03-05"), deadline = due("2026-03-12"))

        assertEquals(2, after.postponements.size)
        assertEquals(1, after.postponementCount(1, now))
    }

    @Test
    fun `earlier, removed and new dates are not postponements`() {
        val earlier = before.reschedule(now, remindFrom = due("2026-02-01"), deadline = due("2026-03-09"))
        val removed = before.reschedule(now, deadline = null)
        val added = task().reschedule(now, deadline = due("2026-03-10"))

        listOf(earlier, removed, added).forEach {
            assertEquals(emptyList<Postponement>(), it.postponements)
            assertEquals(now, it.updatedAt)
        }
    }

    @Test
    fun `without changes the task stays the same`() {
        assertEquals(before, before.reschedule(now))
    }

    @Test
    fun `a missing time means start or end of day`() {
        val timed = task(remindFrom = due("2026-03-01", "10:00"), deadline = due("2026-03-10", "10:00"))

        val wholeDays = timed.reschedule(now, remindFrom = due("2026-03-01"), deadline = due("2026-03-10"))

        assertEquals(listOf(PostponedField.DEADLINE), wholeDays.postponements.map { it.field })
        assertEquals(
            listOf(PostponedField.REMIND_FROM),
            wholeDays
                .reschedule(now, remindFrom = due("2026-03-01", "08:00"), deadline = due("2026-03-10", "23:00"))
                .postponements
                .drop(1)
                .map { it.field },
        )
    }

    @Test
    fun `only postponements within the last weeks count`() {
        val task =
            before
                .reschedule(Instant.parse("2026-02-16T10:00:00Z"), deadline = due("2026-03-11"))
                .reschedule(Instant.parse("2026-02-20T10:00:00Z"), deadline = due("2026-03-12"))
                .reschedule(now, deadline = due("2026-03-13"))

        assertEquals(1, task.postponementCount(1, now))
        assertEquals(2, task.postponementCount(2, now))
        assertEquals(3, task.postponementCount(3, now))
        assertEquals(0, task.postponementCount(0, now))
    }

    @Test
    fun `postponements count across repetitions`() {
        val task =
            before
                .copy(repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))
                .reschedule(now, deadline = due("2026-03-11"))
                .complete(now, ZoneOffset.UTC)
                .reschedule(now.plusSeconds(60), deadline = due("2026-03-20"))

        assertEquals(2, task.postponementCount(4, now.plusSeconds(60)))
    }
}
