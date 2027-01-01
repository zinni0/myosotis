package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

class DayPlanTest {
    /** Ein Freitag. */
    private val today = LocalDate.parse("2027-01-01")

    private fun open(
        id: String,
        remindFrom: String = "2027-01-01",
        deadline: String? = null,
        priority: Priority = Priority.NORMAL,
    ) = task(due(remindFrom), deadline?.let(::due), priority).copy(id = id, title = id)

    private fun List<Task>.ids() = map { it.id }

    @Test
    fun `only open tasks that are due and possible today are planned`() {
        val tasks =
            listOf(
                open("due"),
                open("later", remindFrom = "2027-01-02"),
                open("done").copy(doneAt = Instant.EPOCH),
                open("deleted").copy(deletedAt = Instant.EPOCH),
                open("weekend").copy(days = setOf(DayOfWeek.SATURDAY)),
            )

        assertEquals(listOf("due"), tasks.dayPlan(today).highlighted.ids())
    }

    @Test
    fun `overdue means past the deadline, without one a missed day`() {
        val noon = today.atTime(12, 0)

        assertEquals(true, open("a", deadline = "2026-12-31").isOverdue(noon))
        assertEquals(false, open("a", deadline = "2027-01-01").isOverdue(noon))
        assertEquals(true, task(due("2026-12-01"), due("2027-01-01", "11:00")).isOverdue(noon))
        assertEquals(true, open("a", remindFrom = "2026-12-31").isOverdue(noon))
        assertEquals(false, open("a").isOverdue(noon))
        assertEquals(false, open("a", remindFrom = "2026-12-01", deadline = "2027-02-01").isOverdue(noon))
        assertEquals(false, open("a", deadline = "2026-12-31").copy(doneAt = Instant.EPOCH).isOverdue(noon))
    }

    @Test
    fun `a deadline never ends before the first possible day`() {
        val monday = setOf(DayOfWeek.MONDAY)
        val task = task(due("2027-01-02"), due("2027-01-03", "10:00")).copy(days = monday)

        assertEquals(false, task.isOverdue(LocalDate.parse("2027-01-04").atTime(20, 0)))
        assertEquals(true, task.isOverdue(LocalDate.parse("2027-01-05").atTime(8, 0)))
        val must = open("must", priority = Priority.MUST)
        assertEquals(listOf("must", "1"), listOf(task, must).sortedWith(needOrder(today)).ids())
    }

    @Test
    fun `a missed day without deadline is not overdue on an impossible day`() {
        val task = open("a", remindFrom = "2026-12-28").copy(days = setOf(DayOfWeek.MONDAY))

        assertEquals(false, task.isOverdue(today.atTime(12, 0)))
    }

    @Test
    fun `at most five tasks are highlighted`() {
        val plan = (1..7).map { open("$it") }.dayPlan(today)

        assertEquals(listOf("1", "2", "3", "4", "5"), plan.highlighted.ids())
        assertEquals(listOf("6", "7"), plan.rest.ids())
    }

    @Test
    fun `deadline comes first, then level and how long it is open`() {
        val tasks =
            listOf(
                open("normal"),
                open("must", priority = Priority.MUST),
                open("missed", remindFrom = "2026-12-28"),
                open("important", priority = Priority.IMPORTANT),
                open("soon", deadline = "2027-01-03", priority = Priority.SOMEDAY),
                open("overdue", remindFrom = "2026-12-01", deadline = "2026-12-31", priority = Priority.SOMEDAY),
            )

        assertEquals(
            listOf("overdue", "soon", "must", "missed", "important", "normal"),
            tasks.sortedWith(needOrder(today)).ids(),
        )
    }

    @Test
    fun `a deadline on an impossible day counts from the last possible one`() {
        val shopping = open("shopping", deadline = "2027-01-03").copy(days = setOf(DayOfWeek.FRIDAY))

        assertEquals(
            listOf("shopping", "must"),
            listOf(open("must", priority = Priority.MUST), shopping).sortedWith(needOrder(today)).ids(),
        )
    }

    @Test
    fun `days open are counted across the year from the first possible day`() {
        val task = open("a", remindFrom = "2026-12-26")

        assertEquals(6, task.daysOpen(today))
        assertEquals(0, task.daysOpen(LocalDate.parse("2026-12-20")))
        assertEquals(4, task.copy(days = setOf(DayOfWeek.MONDAY)).daysOpen(today))
    }
}
