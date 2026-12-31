package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MetaPartTest {
    private val state = UiState(now = NOW, today = due("2026-03-02").date)
    private val weekly = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED)

    @Test
    fun `an overdue task only says since when`() {
        val task = task(deadline = due("2026-03-01"), repeat = weekly)

        assertEquals(listOf(MetaPart.Overdue, MetaPart.OpenSince(1)), state.metaParts(task))
    }

    @Test
    fun `missed rounds are shown`() {
        val task = task(deadline = due("2026-02-16"), remindFrom = due("2026-02-16"), repeat = weekly)

        assertEquals(listOf(MetaPart.Overdue, MetaPart.Missed(2)), state.metaParts(task))
    }

    @Test
    fun `with a start date nothing is called overdue`() {
        val task = task(repeat = weekly).copy(notBefore = due("2026-03-05").date)

        val parts = state.metaParts(task)

        assertEquals(false, MetaPart.Overdue in parts)
        assertEquals(MetaPart.StartsOn(due("2026-03-05").date), parts.first())
    }
}
