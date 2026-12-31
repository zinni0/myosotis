package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.ui.formatDue
import io.github.zinni0.myosotis.app.ui.pickerDate
import io.github.zinni0.myosotis.app.ui.toPickerMillis
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FormatTest {
    @Test
    fun `dates are written in German`() {
        assertEquals("5. März 2026", formatDue(due("2026-03-05")))
        assertEquals("5. März 2026, 08:30", formatDue(due("2026-03-05", "08:30")))
    }

    @Test
    fun `picker millis keep the day`() {
        listOf("1970-01-01", "2026-03-29", "9999-12-31").map { due(it).date }.forEach {
            assertEquals(it, pickerDate(it.toPickerMillis()))
        }
    }
}
