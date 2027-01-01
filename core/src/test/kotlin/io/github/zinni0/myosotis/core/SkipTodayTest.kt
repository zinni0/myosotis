package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class SkipTodayTest {
    /** Ein Freitag. */
    private val friday = LocalDate.parse("2027-01-01")
    private val now = Instant.parse("2027-01-01T10:00:00Z")
    private val weekly =
        task(due("2027-01-01"), repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))
            .copy(days = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY))

    @Test
    fun `only the current round moves to the next possible day`() {
        val skipped = weekly.skipToday(now, friday)

        assertEquals(LocalDate.parse("2027-01-04"), skipped.startDate)
        assertEquals(weekly.remindFrom, skipped.remindFrom)
        assertEquals(1, skipped.postponementCount(4, now.plusSeconds(1)))
        assertEquals(emptyList<Task>(), listOf(skipped).dayPlan(friday).highlighted)
    }

    @Test
    fun `not today does not reset how long a task is open or that it is overdue`() {
        val monday = LocalDate.parse("2027-01-04")
        val skipped = weekly.skipToday(now, friday)

        assertEquals(3, skipped.daysOpen(monday))
        assertEquals(true, skipped.isOverdue(monday.atTime(8, 0)))
    }

    @Test
    fun `the series keeps its rhythm`() {
        val done = weekly.skipToday(now, friday).complete(Instant.parse("2027-01-04T10:00:00Z"), ZoneOffset.UTC)

        assertEquals(due("2027-01-08"), done.remindFrom)
        assertEquals(null, done.notBefore)
    }

    @Test
    fun `a second skip or a task that is not due changes nothing`() {
        val skipped = weekly.skipToday(now, friday)

        assertEquals(skipped, skipped.skipToday(now, friday))
        assertEquals(weekly, weekly.skipToday(now, friday.minusDays(1)))
        // Samstag ist kein möglicher Tag.
        assertEquals(weekly, weekly.skipToday(now, friday.plusDays(1)))
    }

    @Test
    fun `a deadline stays and the reminder time moves with the round`() {
        val task = task(due("2027-01-01", "15:00"), due("2027-01-01")).skipToday(now, friday)

        assertEquals(due("2027-01-01"), task.deadline)
        assertEquals(true, task.isOverdue(LocalDateTime.parse("2027-01-02T08:00")))
        assertEquals(Instant.parse("2027-01-02T15:00:00Z"), task.nextReminder(now, ZoneOffset.UTC))
    }

    @Test
    fun `moving remindFrom by hand ends the pause`() {
        val skipped = weekly.skipToday(now, friday)

        assertEquals(skipped.notBefore, skipped.reschedule(now, deadline = due("2027-02-01")).notBefore)
        assertEquals(null, skipped.reschedule(now, remindFrom = due("2027-02-01")).notBefore)
    }

    @Test
    fun `the field survives reading and writing`() {
        val tasks = listOf(weekly.skipToday(now, friday))

        assertEquals(tasks, TaskJson.decode(TaskJson.encode(tasks)))
        assertEquals(false, "notBefore" in TaskJson.encode(listOf(weekly)))
    }
}
