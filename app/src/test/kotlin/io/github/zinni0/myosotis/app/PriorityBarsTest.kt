package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Priority
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PriorityBarsTest {
    @Test
    fun `five bars rise from left to right`() {
        assertEquals(listOf(6f, 8.5f, 11f, 13.5f, 16f), priorityBars(Priority.NORMAL).map { it.height })
    }

    @Test
    fun `as many bars are filled as the level says`() {
        Priority.entries.forEach { priority ->
            val filled = priorityBars(priority).map { it.filled }

            assertEquals(List(5) { it < priority.level }, filled, priority.name)
        }
    }
}
