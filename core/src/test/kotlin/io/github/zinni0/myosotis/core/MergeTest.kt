package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.ZoneOffset

class MergeTest {
    private val zone = ZoneOffset.UTC
    private val early = Instant.parse("2027-01-04T10:00:00Z")
    private val late = early.plusSeconds(60)
    private val leaves = Subtask(id = "leaves", title = "Blätter")
    private val cactus = Subtask(id = "cactus", title = "Kakteen", rhythm = Rhythm(2, RepeatUnit.WEEKS))
    private val weekly =
        task(due("2026-12-14"), repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))
            .copy(subtasks = listOf(leaves, cactus))

    /** Beide Richtungen müssen dasselbe ergeben, und das muss sich speichern lassen. */
    private fun merged(
        base: Task,
        local: Task,
        remote: Task,
    ): Task {
        val result = merge(listOf(base), listOf(local), listOf(remote), zone)
        assertEquals(result, merge(listOf(base), listOf(remote), listOf(local), zone))
        // Erneutes Zusammenführen ändert nichts mehr.
        assertEquals(result, merge(listOf(base), result, listOf(local), zone))
        assertEquals(result, merge(listOf(base), result, listOf(remote), zone))
        assertEquals(result, TaskJson.decode(TaskJson.encode(result)))
        return result.single()
    }

    private fun Task.titled(
        title: String,
        at: Instant,
    ) = copy(title = title, updatedAt = at)

    private fun Task.deleted(at: Instant) = copy(deletedAt = at, updatedAt = at)

    private fun Task.renameSubtask(
        id: String,
        title: String,
        at: Instant,
    ) = copy(subtasks = subtasks.map { if (it.id == id) it.copy(title = title) else it }, updatedAt = at)

    private fun Task.without(
        id: String,
        at: Instant,
    ) = copy(subtasks = subtasks.filter { it.id != id }, updatedAt = at)

    @Test
    fun `changes of different fields are both kept`() {
        val result = merged(weekly, weekly.titled("Balkon", early), weekly.copy(notes = "abends", updatedAt = late))

        assertEquals("Balkon", result.title)
        assertEquals("abends", result.notes)
        assertEquals(late, result.updatedAt)
    }

    @Test
    fun `for the same field the newer one wins`() {
        assertEquals("Neu", merged(weekly, weekly.titled("Alt", early), weekly.titled("Neu", late)).title)
        merged(weekly, weekly.titled("A", late), weekly.titled("B", late))
    }

    @Test
    fun `an unchanged side yields the other one, including its undo`() {
        val done = weekly.complete(early, zone)

        assertEquals(done, merged(weekly, weekly, done))
        assertEquals(done, merged(weekly, done, done))
    }

    @Test
    fun `a remembered state is dropped when both changed the task`() {
        val result = merged(weekly, weekly.complete(early, zone), weekly.titled("Balkon", late))

        assertEquals(due("2027-01-11"), result.remindFrom)
        assertEquals("Balkon", result.title)
        assertNull(result.undo)
    }

    @Test
    fun `a completion wins against newer changes of the schedule`() {
        val done = weekly.complete(early, zone)
        val today = late.atZone(zone).toLocalDate()
        val changes =
            listOf(
                weekly.skipToday(late, today),
                weekly.reschedule(late, deadline = due("2027-02-01")),
                weekly.copy(repeat = Repeat(3, RepeatUnit.DAYS, RepeatBasis.COMPLETION), updatedAt = late),
            )

        changes.forEach {
            val result = merged(weekly, done, it)

            assertEquals(done.remindFrom, result.remindFrom)
            assertEquals(done.deadline, result.deadline)
            assertEquals(done.repeat, result.repeat)
            assertEquals(early, result.doneAt)
            assertNull(result.notBefore)
            assertEquals(done.subtasks, result.subtasks)
            assertEquals(done.missed, result.missed)
            assertEquals(result.missed, result.complete(late.plusSeconds(1), zone).missed)
        }
    }

    @Test
    fun `a check of the old round does not carry into the new one`() {
        val done = weekly.complete(early, zone)
        val checked = weekly.checkSubtask("leaves", late, zone)
        val added = weekly.copy(subtasks = weekly.subtasks + Subtask(id = "soil", title = "Erde", doneAt = late))

        val result = merged(weekly, done, checked)

        assertEquals(done.subtasks, result.subtasks)
        assertEquals(done.missed, result.missed)
        assertNull(merged(weekly, done, added.copy(updatedAt = late)).subtasks.last().doneAt)
    }

    @Test
    fun `completing the same round twice records its missed rounds once`() {
        val first = weekly.complete(early, zone)
        val second = weekly.complete(late, zone)

        val result = merged(weekly, first, second)

        assertEquals(second.missed, result.missed)
        assertEquals(second.remindFrom, result.remindFrom)
        assertEquals(late, result.doneAt)
    }

    @Test
    fun `the same postponement on both sides counts once`() {
        val today = early.atZone(zone).toLocalDate()

        val result = merged(weekly, weekly.skipToday(early, today), weekly.skipToday(late, today))

        assertEquals(1, result.postponements.size)
    }

    @Test
    fun `different postponements are all kept, in order`() {
        val first = weekly.reschedule(early, remindFrom = due("2027-01-05"))
        val second = weekly.reschedule(late, remindFrom = due("2027-01-06"))

        assertEquals(listOf(early, late), merged(weekly, second, first).postponements.map { it.at })
    }

    @Test
    fun `history removed by undo does not come back`() {
        val done = weekly.complete(early, zone)
        val undone = done.undoLast(late)

        val result = merged(done, undone, done.titled("Balkon", late.plusSeconds(1)))

        assertEquals(emptyList<MissedRounds>(), result.missed)
        assertEquals(weekly.remindFrom, result.remindFrom)
    }

    @Test
    fun `checking a subtask and renaming it are both kept`() {
        val checked = weekly.checkSubtask("leaves", early, zone)

        val result = merged(weekly, checked, weekly.renameSubtask("leaves", "Laub", late))

        assertEquals("Laub", result.subtasks.first().title)
        assertEquals(early, result.subtasks.first().doneAt)
    }

    @Test
    fun `a check with its own rhythm survives a newer completion`() {
        val checked = weekly.checkSubtask("cactus", early, zone)

        val result = merged(weekly, checked, weekly.complete(late, zone))

        assertEquals(early, result.subtasks[1].doneAt)
    }

    @Test
    fun `subtasks added on both sides are kept, newer side first`() {
        val local = weekly.addSubtask("Dünger", early)
        val remote = weekly.addSubtask("Erde", late)

        val result = merged(weekly, local, remote)

        assertEquals(listOf("Blätter", "Kakteen", "Erde", "Dünger"), result.subtasks.map { it.title })
    }

    @Test
    fun `an edited subtask survives its removal, an untouched one does not`() {
        val removed = weekly.without("leaves", late)

        val edited = merged(weekly, removed, weekly.renameSubtask("leaves", "Laub", early))
        val untouched = merged(weekly, removed, weekly.titled("Balkon", early))
        val closed = merged(weekly, removed, weekly.complete(early, zone))

        assertEquals(listOf("Kakteen", "Laub"), edited.subtasks.map { it.title }.sorted())
        assertEquals(listOf("cactus"), untouched.subtasks.map { it.id })
        assertEquals(listOf("cactus"), closed.subtasks.map { it.id })
    }

    @Test
    fun `changing the kind clears the check of the old one`() {
        val once = weekly.copy(subtasks = listOf(leaves.copy(once = true), cactus), updatedAt = early)
        val own = weekly.copy(subtasks = listOf(leaves.copy(rhythm = cactus.rhythm), cactus), updatedAt = late)

        val result = merged(weekly, once, own).subtasks.first()
        val checked = merged(weekly, weekly.checkSubtask("leaves", late, zone), once).subtasks.first()

        assertEquals(cactus.rhythm to false, result.rhythm to result.once)
        assertNull(checked.doneAt)
        assertEquals(true, checked.once)
    }

    @Test
    fun `taking a check back counts as editing`() {
        val checked = weekly.checkSubtask("cactus", early, zone)

        val result = merged(checked, checked.without("cactus", late), checked.uncheckSubtask("cactus", early))

        assertNull(result.subtasks.single { it.id == "cactus" }.doneAt)
    }

    @Test
    fun `sorting is kept when the other side only adds`() {
        val sorted = weekly.copy(subtasks = listOf(cactus, leaves), updatedAt = early)

        val result = merged(weekly, sorted, weekly.addSubtask("Erde", late))

        assertEquals(listOf("Kakteen", "Blätter", "Erde"), result.subtasks.map { it.title })
    }

    @Test
    fun `checks of both sides complete the round`() {
        val first = weekly.checkSubtask("leaves", early, zone)
        val second = weekly.checkSubtask("cactus", late, zone)

        val result = merged(weekly, first, second)

        assertEquals(due("2027-01-11"), result.remindFrom)
        assertEquals(late, result.doneAt)
        assertEquals(listOf(null, late), result.subtasks.map { it.doneAt })
        assertNull(result.undo)
    }

    @Test
    fun `checked one time subtasks of both sides complete the round`() {
        val once =
            weekly.copy(
                subtasks = listOf(leaves.copy(once = true), cactus.copy(id = "buy", rhythm = null, once = true)),
            )

        val result = merged(once, once.checkSubtask("leaves", early, zone), once.checkSubtask("buy", late, zone))

        assertEquals(emptyList<Subtask>(), result.subtasks)
        assertEquals(late, result.doneAt)
    }

    @Test
    fun `removing a one time subtask on both sides completes nothing`() {
        val once = weekly.copy(subtasks = listOf(leaves.copy(once = true)))

        val result = merged(once, once.without("leaves", early), once.without("leaves", late))

        assertNull(result.doneAt)
        assertEquals(once.remindFrom, result.remindFrom)
    }

    @Test
    fun `a check after completing the same round stays`() {
        val first = weekly.complete(early, zone)
        val second = weekly.complete(late, zone)
        val checked = first.checkSubtask("leaves", late.plusSeconds(60), zone)

        val result = merged(weekly, checked, second)

        assertEquals(late.plusSeconds(60), result.subtasks.first().doneAt)
        assertEquals(second.remindFrom, result.remindFrom)
        assertEquals(checked.missed.last(), result.missed.last())
    }

    @Test
    fun `the round completed further wins over a later completion`() {
        val twice = weekly.complete(early, zone).complete(early.plusSeconds(1), zone)
        val once = weekly.complete(late, zone)

        val result = merged(weekly, twice, once)

        assertEquals(twice.remindFrom, result.remindFrom)
        assertEquals(twice.doneAt, result.doneAt)
    }

    @Test
    fun `a removed but checked subtask stays when merged again`() {
        val done = weekly.complete(early, zone).without("leaves", early)
        val checked = weekly.checkSubtask("leaves", late, zone)
        val before = checked.copy(updatedAt = early)
        val unchecked = before.uncheckSubtask("leaves", late)

        assertEquals(2, merged(weekly, done, checked).subtasks.size)
        assertEquals(2, merged(before, before.complete(late, zone).without("leaves", late), unchecked).subtasks.size)
    }

    @Test
    fun `a removed but checked subtask stays when merging completes the round`() {
        val three = weekly.copy(subtasks = weekly.subtasks + Subtask(id = "soil", title = "Erde"))
        val local = three.without("leaves", early).checkSubtask("cactus", late, zone)
        val remote = three.checkSubtask("leaves", late, zone).without("soil", late)

        val result = merged(three, local, remote)

        assertEquals(due("2027-01-11"), result.remindFrom)
        assertEquals(listOf("cactus", "leaves"), result.subtasks.map { it.id }.sorted())
    }

    @Test
    fun `clearing an earlier check by completing the round is not editing`() {
        val soil = Subtask(id = "soil", title = "Erde")
        val base = weekly.copy(subtasks = listOf(leaves.copy(previousDoneAt = early.minusSeconds(86_400)), soil))
        val checked = base.checkSubtask("leaves", early, zone).checkSubtask("soil", early.plusSeconds(1), zone)

        val result = merged(base, checked, base.without("leaves", late))

        assertEquals(listOf("soil"), result.subtasks.map { it.id })
    }

    @Test
    fun `editing wins against deleting`() {
        assertNull(merged(weekly, weekly.deleted(late), weekly.titled("Balkon", early)).deletedAt)
        assertEquals(late, merged(weekly, weekly.deleted(late), weekly).deletedAt)
        assertEquals(late, merged(weekly, weekly.deleted(early), weekly.deleted(late)).deletedAt)
    }

    @Test
    fun `new tasks of both sides are kept`() {
        val own = weekly.copy(id = "2")
        val theirs = weekly.copy(id = "3")

        val result = merge(listOf(weekly), listOf(weekly, own), listOf(weekly, theirs), zone)

        assertEquals(result, merge(listOf(weekly), listOf(weekly, theirs), listOf(weekly, own), zone))
        assertEquals(setOf("1", "2", "3"), result.map { it.id }.toSet())
        assertEquals(listOf(weekly, theirs), merge(listOf(weekly), listOf(weekly), listOf(weekly, theirs), zone))
    }

    @Test
    fun `an empty or shortened file deletes nothing`() {
        val second = weekly.copy(id = "2")
        val both = listOf(weekly, second)

        assertEquals(both, merge(both, both, emptyList(), zone))
        assertEquals(both, merge(both, emptyList(), both, zone))
        assertEquals(both, merge(both, emptyList(), emptyList(), zone))
        assertEquals(both, merge(both, both, listOf(weekly), zone))
    }

    @Test
    fun `duplicate ids are rejected`() {
        val twice = weekly.copy(subtasks = listOf(leaves, leaves))

        assertThrows<IllegalArgumentException> { merge(emptyList(), listOf(weekly, weekly), emptyList(), zone) }
        assertThrows<IllegalArgumentException> { merge(emptyList(), emptyList(), listOf(twice), zone) }
    }
}
