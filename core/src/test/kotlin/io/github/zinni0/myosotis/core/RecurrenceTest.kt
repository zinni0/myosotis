package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class RecurrenceTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun Task.completeOn(at: String) = complete(Instant.parse(at), berlin)

    private fun repeating(
        deadline: String,
        unit: RepeatUnit,
        basis: RepeatBasis = RepeatBasis.SCHEDULED,
        interval: Int = 1,
    ) = task(remindFrom = due(deadline), deadline = due(deadline), repeat = Repeat(interval, unit, basis))

    private fun Task.deadlineDate() = deadline?.date.toString()

    @Test
    fun `a task without repetition is done`() {
        val done = task().completeOn("2026-03-02T10:00:00Z")

        assertEquals(Instant.parse("2026-03-02T10:00:00Z"), done.doneAt)
        assertEquals(done.doneAt, done.updatedAt)
        assertEquals(true, done.isDone)
    }

    @Test
    fun `done or deleted tasks stay unchanged`() {
        val done = task().completeOn("2026-03-02T10:00:00Z")
        val deleted = task().copy(deletedAt = Instant.parse("2026-03-01T00:00:00Z"))

        assertEquals(done, done.completeOn("2026-04-01T00:00:00Z"))
        assertEquals(deleted, deleted.completeOn("2026-04-01T00:00:00Z"))
    }

    @Test
    fun `scheduled repetition keeps times, lead time and history`() {
        val history =
            listOf(Postponement(Instant.EPOCH, PostponedField.DEADLINE, due("2026-03-01"), due("2026-03-10")))
        val before =
            task(
                remindFrom = due("2026-03-07", "09:30"),
                deadline = due("2026-03-10", "18:00"),
                repeat = Repeat(2, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED),
            ).copy(postponements = history)

        val after = before.completeOn("2026-03-12T10:00:00Z")

        assertEquals(due("2026-03-21", "09:30"), after.remindFrom)
        assertEquals(due("2026-03-24", "18:00"), after.deadline)
        assertEquals(history, after.postponements)
        assertEquals(Instant.parse("2026-03-12T10:00:00Z"), after.doneAt)
        assertEquals(false, after.isDone)
    }

    @Test
    fun `without deadline remindFrom is moved`() {
        val before = task(repeat = Repeat(3, RepeatUnit.DAYS, RepeatBasis.SCHEDULED))

        val after = before.completeOn("2026-03-01T10:00:00Z")

        assertEquals(due("2026-03-04"), after.remindFrom)
        assertNull(after.deadline)
    }

    @Test
    fun `missed dates are skipped`() {
        val after = repeating("2026-03-01", RepeatUnit.WEEKS).completeOn("2026-03-20T10:00:00Z")

        assertEquals("2026-03-22", after.deadlineDate())
    }

    @Test
    fun `early completion moves by one interval`() {
        val after = repeating("2026-03-10", RepeatUnit.WEEKS).completeOn("2026-03-01T10:00:00Z")

        assertEquals("2026-03-17", after.deadlineDate())
    }

    @Test
    fun `repetition from completion starts at the local completion date`() {
        val before = repeating("2026-03-01", RepeatUnit.DAYS, RepeatBasis.COMPLETION, interval = 5)

        // In Berlin ist schon der 21. März.
        val after = before.completeOn("2026-03-20T23:30:00Z")

        assertEquals("2026-03-26", after.deadlineDate())
    }

    @Test
    fun `month end returns after a short month`() {
        val january = repeating("2027-01-31", RepeatUnit.MONTHS)

        val february = january.completeOn("2027-01-31T10:00:00Z")
        val march = february.completeOn("2027-02-28T10:00:00Z")
        val april = march.completeOn("2027-03-31T10:00:00Z")

        assertEquals("2027-02-28", february.deadlineDate())
        assertEquals("2027-03-31", march.deadlineDate())
        assertEquals("2027-04-30", april.deadlineDate())
    }

    @Test
    fun `skipping over a short month keeps the month end`() {
        val after = repeating("2027-01-31", RepeatUnit.MONTHS).completeOn("2027-03-15T10:00:00Z")

        assertEquals("2027-03-31", after.deadlineDate())
    }

    @Test
    fun `a date moved by hand replaces the remembered day`() {
        val february = repeating("2027-01-31", RepeatUnit.MONTHS).completeOn("2027-01-31T10:00:00Z")
        val moved = february.copy(deadline = due("2027-02-15"))

        assertEquals("2027-03-15", moved.completeOn("2027-02-15T10:00:00Z").deadlineDate())
    }

    @Test
    fun `leap day returns in the next leap year`() {
        var task = repeating("2028-02-29", RepeatUnit.YEARS)

        val dates =
            (2028..2031).map { year ->
                task = task.completeOn("$year-02-28T10:00:00Z")
                task.deadlineDate()
            }

        assertEquals(listOf("2029-02-28", "2030-02-28", "2031-02-28", "2032-02-29"), dates)
    }

    @Test
    fun `month end from completion is shortened`() {
        val before = repeating("2027-01-01", RepeatUnit.MONTHS, RepeatBasis.COMPLETION)

        assertEquals("2027-02-28", before.completeOn("2027-01-31T10:00:00Z").deadlineDate())
    }

    @Test
    fun `clock change does not shift date or time`() {
        val before =
            task(
                remindFrom = due("2026-03-28", "02:30"),
                repeat = Repeat(1, RepeatUnit.DAYS, RepeatBasis.SCHEDULED),
            )

        // Am 29. März 2026 fehlt in Berlin die Stunde ab 2 Uhr.
        val after = before.completeOn("2026-03-28T22:30:00Z")

        assertEquals(due("2026-03-29", "02:30"), after.remindFrom)
    }
}
