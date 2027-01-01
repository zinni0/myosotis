package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DaysTest {
    /** 2027-01-02 ist ein Samstag. */
    private val saturday = LocalDate.parse("2027-01-02")
    private val fridays = task().copy(days = setOf(DayOfWeek.FRIDAY))

    @Test
    fun `without days every day is possible`() {
        assertEquals(saturday, task().firstPossibleDayFrom(saturday))
        assertEquals(saturday, task().lastPossibleDayUntil(saturday))
    }

    @Test
    fun `the next and last possible day cross the year`() {
        assertEquals(LocalDate.parse("2027-01-08"), fridays.firstPossibleDayFrom(saturday))
        assertEquals(LocalDate.parse("2027-01-01"), fridays.lastPossibleDayUntil(saturday))
        assertEquals(LocalDate.parse("2026-12-25"), fridays.lastPossibleDayUntil(LocalDate.parse("2026-12-31")))
    }

    @Test
    fun `days are written as names and survive reading`() {
        val tasks = listOf(task().copy(days = setOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY)))

        val text = TaskJson.encode(tasks)

        assertEquals(tasks, TaskJson.decode(text))
        assertEquals(true, "\"monday\"" in text)
        assertThrows(IllegalArgumentException::class.java) { TaskJson.decode(text.replace("monday", "montag")) }
    }
}
