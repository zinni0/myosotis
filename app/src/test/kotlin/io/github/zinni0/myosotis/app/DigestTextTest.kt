package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.digestLines
import io.github.zinni0.myosotis.core.DayPlan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DigestTextTest {
    @Test
    fun `the rest follows under its heading`() {
        val plan = DayPlan(listOf(task("a")), listOf(task("b")))

        assertEquals(listOf("a", "Rest", "b"), digestLines(plan, "Rest") { it.id })
        assertEquals(listOf("a"), digestLines(plan.copy(rest = emptyList()), "Rest") { it.id })
    }

    @Test
    fun `unusable stored times fall back to the standard`() {
        val standard = digestTimesOf(null, null)

        assertEquals(standard, digestTimesOf("kaputt", null))
        assertEquals(standard, digestTimesOf("19:00", "18:00"))
        assertEquals("06:30", digestTimesOf("06:30", null).morning.toString())
    }
}
