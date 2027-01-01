package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class SubtasksTest {
    private val zone = ZoneOffset.UTC
    private val now = Instant.parse("2027-01-04T10:00:00Z")
    private val today = LocalDate.parse("2027-01-04")
    private val leaves = Subtask(id = "leaves", title = "Blätter")
    private val cactus = Subtask(id = "cactus", title = "Kakteen", rhythm = Rhythm(2, RepeatUnit.WEEKS))
    private val buy = Subtask(id = "buy", title = "Dünger", once = true)

    private fun plants(vararg subtasks: Subtask) =
        task(due("2027-01-04"), repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))
            .copy(subtasks = subtasks.toList())

    private fun Task.check(
        id: String,
        at: Instant = now,
    ) = checkSubtask(id, at, zone)

    private fun Task.state(
        id: String,
        on: LocalDate = today,
    ) = stateOf(subtasks.first { it.id == id }, on, zone)

    @Test
    fun `checking the last due one completes the round`() {
        val first = plants(leaves, cactus).check("leaves")
        assertEquals(due("2027-01-04"), first.remindFrom)

        val done = first.check("cactus")

        assertEquals(due("2027-01-11"), done.remindFrom)
        assertEquals(null, done.subtasks.first { it.id == "leaves" }.doneAt)
        assertEquals(now, done.subtasks.first { it.id == "cactus" }.doneAt)
    }

    @Test
    fun `an own rhythm counts from the last check`() {
        val done = plants(leaves, cactus).check("cactus").check("leaves")

        assertEquals(SubtaskState.DUE, done.state("leaves", today.plusWeeks(1)))
        assertEquals(SubtaskState.AHEAD, done.state("cactus", today.plusWeeks(1)))
        assertEquals(SubtaskState.DUE, done.state("cactus", today.plusWeeks(2)))
    }

    @Test
    fun `only those allowed can be done ahead, which restarts their rhythm`() {
        val checked = cactus.copy(doneAt = now.minusSeconds(86_400))
        val fixed = checked.copy(id = "fixed", early = false)
        val task = plants(leaves, checked, fixed)

        assertEquals(now, task.check("cactus").subtasks[1].doneAt)
        assertEquals(task, task.check("fixed"))
    }

    @Test
    fun `one time ones vanish, open ones stay and are marked`() {
        val task = plants(leaves, buy)
        assertEquals(listOf("leaves"), task.check("buy").subtasks.map { it.id })

        val closed = task.complete(now, zone)

        assertEquals(listOf(true, true), closed.subtasks.map { it.carried })
        assertEquals(listOf("leaves"), closed.check("buy", now.plusSeconds(604_800)).subtasks.map { it.id })
    }

    @Test
    fun `undo brings back a removed one and the round, but keeps newly added ones`() {
        val before = plants(buy)
        val after = before.check("buy").addSubtask("Untersetzer", now)

        val undone = after.undoLast(now)

        assertEquals(before.remindFrom, undone.remindFrom)
        assertEquals(listOf("Dünger", "Untersetzer"), undone.subtasks.map { it.title })
    }

    @Test
    fun `a single check can be taken back`() {
        val task = plants(leaves, cactus, buy)

        val undone = task.check("leaves").check("cactus").uncheckSubtask("leaves", now)

        assertEquals(null, undone.subtasks[0].doneAt)
        assertEquals(now, undone.subtasks[1].doneAt)
    }

    @Test
    fun `without a remembered state the check before stays`() {
        val first = now.minusSeconds(2_419_200)
        val task = plants(leaves, cactus.copy(doneAt = first))

        // Etwa nach einer Änderung im Editor.
        val undone = task.check("cactus").copy(undo = null).uncheckSubtask("cactus", now)

        assertEquals(first, undone.subtasks[1].doneAt)
    }

    @Test
    fun `blank titles are not added and subtasks survive reading`() {
        val task = plants(leaves, cactus, buy)

        assertEquals(task, task.addSubtask("  ", now))
        assertEquals(listOf(task), TaskJson.decode(TaskJson.encode(listOf(task))))
    }
}
