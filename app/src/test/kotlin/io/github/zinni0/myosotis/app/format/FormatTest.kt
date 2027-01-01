package io.github.zinni0.myosotis.app.format

import io.github.zinni0.myosotis.app.due
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FormatTest {
    @Test
    fun `dates are written in German`() {
        assertEquals("5. März 2026", formatDue(due("2026-03-05")))
        assertEquals("5. März 2026, 08:30", formatDue(due("2026-03-05", "08:30")))
    }

    @Test
    fun `the heading names the weekday`() {
        assertEquals("Freitag, 1. Januar", formatDayHeading(due("2027-01-01").date))
    }

    @Test
    fun `the current year is left out`() {
        val today = due("2026-03-01").date

        assertEquals("5. März, 08:30", formatDue(due("2026-03-05", "08:30"), today))
        assertEquals("5. März 2027", formatDue(due("2027-03-05"), today))
    }

    @Test
    fun `picker millis keep the day`() {
        listOf("1970-01-01", "2026-03-29", "9999-12-31").map { due(it).date }.forEach {
            assertEquals(it, pickerDate(it.toPickerMillis()))
        }
    }
}
