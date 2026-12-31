package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class MissedTest {
    private val zone = ZoneOffset.UTC
    private val monday = LocalDate.parse("2027-01-04")
    private val leaves = Subtask(id = "leaves", title = "Blätter")
    private val cactus = Subtask(id = "cactus", title = "Kakteen", rhythm = Rhythm(2, RepeatUnit.WEEKS))
    private val weekly =
        task(due("2027-01-04"), repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))

    private fun at(date: LocalDate): Instant = date.atTime(10, 0).toInstant(zone)

    private fun Task.missedBy(
        id: String,
        on: LocalDate,
    ) = missedRounds(subtasks.first { it.id == id }, on, zone)

    @Test
    fun `every new round while open counts once`() {
        assertEquals(0, weekly.missedRounds(monday.plusDays(6)))
        assertEquals(1, weekly.missedRounds(monday.plusWeeks(1)))
        assertEquals(3, weekly.missedRounds(monday.plusDays(22)))
        assertEquals(0, task().missedRounds(monday.plusWeeks(5)))
    }

    @Test
    fun `rounds on impossible days are not counted twice`() {
        val daily = weekly.copy(repeat = Repeat(1, RepeatUnit.DAYS, RepeatBasis.SCHEDULED))
        val mondays = daily.copy(days = setOf(DayOfWeek.MONDAY))

        assertEquals(2, mondays.missedRounds(monday.plusDays(14)))
    }

    @Test
    fun `checking off resets the count and keeps the history`() {
        val today = monday.plusDays(15)

        val done = weekly.complete(at(today), zone)

        assertEquals(0, done.missedRounds(today))
        assertEquals(listOf(MissedRounds(at(today), 2)), done.missed)
        assertEquals(emptyList<MissedRounds>(), done.undoLast(at(today)).missed)
    }

    @Test
    fun `a subtask left open carries its count until it is checked`() {
        // Ein zweiter Unterpunkt, damit der Haken nicht schon die Runde abschließt.
        val both = listOf(leaves, leaves.copy(id = "fern", title = "Farn"))
        val closed = weekly.copy(subtasks = both).complete(at(monday), zone)
        val nextWeek = monday.plusWeeks(2)
        assertEquals(2, closed.missedBy("leaves", nextWeek))

        val checked = closed.checkSubtask("leaves", at(nextWeek), zone)

        assertEquals(listOf(MissedRounds(at(nextWeek), 2, "leaves")), checked.missed.filter { it.subtaskId != null })
        assertEquals(0, checked.subtasks.first().missed)
        val undone = checked.uncheckSubtask("leaves", at(nextWeek))
        assertEquals(emptyList<MissedRounds>(), undone.missed.filter { it.subtaskId != null })
    }

    @Test
    fun `an own rhythm counts its own rounds`() {
        val task = weekly.copy(subtasks = listOf(cactus.copy(doneAt = at(monday))))

        assertEquals(0, task.missedBy("cactus", monday.plusWeeks(2)))
        assertEquals(1, task.missedBy("cactus", monday.plusWeeks(4)))
    }

    @Test
    fun `a never checked own rhythm keeps counting over several rounds`() {
        val task = weekly.copy(subtasks = listOf(cactus, leaves))

        val after = (0L..3).fold(task) { it, week -> it.complete(at(monday.plusWeeks(week)), zone) }

        assertEquals(monday, after.subtasks.first().dueSince)
        assertEquals(2, after.missedBy("cactus", monday.plusWeeks(4)))
        assertEquals(SubtaskState.DUE, after.stateOf(after.subtasks.first(), monday.plusWeeks(3), zone))
    }

    @Test
    fun `one time subtasks never count`() {
        val buy = Subtask(id = "buy", title = "Dünger", once = true)
        val closed = weekly.copy(subtasks = listOf(buy)).complete(at(monday), zone)

        assertEquals(0, closed.missedBy("buy", monday.plusWeeks(3)))
    }

    @Test
    fun `a new subtask counts only from when it was added`() {
        val added = monday.plusDays(15)
        val late =
            weekly.copy(
                subtasks =
                    listOf(
                        leaves.copy(addedAt = at(added)),
                        cactus.copy(addedAt = at(added)),
                    ),
            )

        assertEquals(0, late.missedBy("leaves", added))
        assertEquals(1, late.missedBy("leaves", monday.plusWeeks(3)))
        assertEquals(0, late.missedBy("cactus", added.plusWeeks(1)))
        assertEquals(1, late.missedBy("cactus", added.plusWeeks(2)))
    }

    @Test
    fun `missed rounds survive reading the file`() {
        val task =
            weekly.copy(
                subtasks = listOf(leaves.copy(missed = 2)),
                missed = listOf(MissedRounds(at(monday), 1)),
            )

        assertEquals(listOf(task), TaskJson.decode(TaskJson.encode(listOf(task))))
    }
}
