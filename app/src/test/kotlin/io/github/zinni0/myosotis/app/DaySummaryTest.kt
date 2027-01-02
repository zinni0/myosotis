package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DaySummaryTest {
    @Test
    fun `without tasks there is nothing to do`() {
        assertEquals(DaySummary.Nothing, TodayList().summary)
    }

    @Test
    fun `later tasks do not count for today`() {
        assertEquals(DaySummary.Nothing, TodayList(later = listOf(task())).summary)
    }

    @Test
    fun `with everything ticked off all is done`() {
        assertEquals(DaySummary.AllDone, TodayList(doneToday = 2).summary)
    }

    @Test
    fun `open tasks include the rest and the overdue ones`() {
        val list = TodayList(overdue = listOf(task()), today = listOf(task()), rest = listOf(task()), doneToday = 2)

        assertEquals(DaySummary.Open(open = 3, overdue = 1), list.summary)
    }

    @Test
    fun `without overdue tasks only the open ones count`() {
        assertEquals(DaySummary.Open(open = 1, overdue = 0), TodayList(today = listOf(task())).summary)
    }
}
