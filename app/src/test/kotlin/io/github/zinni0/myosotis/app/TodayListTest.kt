package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import io.github.zinni0.myosotis.core.Task
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class TodayListTest {
    private val now = LocalDateTime.parse("2026-03-02T12:00")

    private fun list(vararg tasks: Task) = todayList(tasks.toList().visible(now.toLocalDate()), now, ZONE)

    private fun List<Task>.ids() = map { it.id }

    private fun fresh(id: String) = task(id, remindFrom = due("2026-03-02"))

    @Test
    fun `overdue, five for today, the rest and later ones are separated`() {
        val tasks = (1..6).map { fresh("$it") } + task("old") + task("next", remindFrom = due("2026-03-09"))

        val list = list(*tasks.toTypedArray())

        assertEquals(listOf("old"), list.overdue.ids())
        assertEquals(listOf("1", "2", "3", "4", "5"), list.today.ids())
        assertEquals(listOf("6"), list.rest.ids())
        assertEquals(listOf("next"), list.later.ids())
    }

    @Test
    fun `progress counts what was done today, repetitions too`() {
        val weekly =
            task("weekly", remindFrom = due("2026-03-09"), repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))
                .copy(doneAt = NOW)
        val once = fresh("once").copy(doneAt = NOW)
        val old = fresh("old").copy(doneAt = NOW.minusSeconds(200_000))

        val list = list(fresh("open"), weekly, once, old)

        assertEquals(2, list.doneToday)
        assertEquals(3, list.total)
        assertEquals(listOf("weekly", "once", "old").toSet(), list.done.ids().toSet())
        assertEquals("old", list.done.ids().last())
        assertEquals(listOf("weekly"), list.later.ids())
    }

    @Test
    fun `an empty list has no progress`() {
        assertEquals(0f, list().progress)
        assertEquals(true, list().nothingLeft)
    }
}
