package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TaskListTest {
    private val weekly = task(repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))

    @Test
    fun `a second tap on done does not skip a repetition`() {
        val once = listOf(weekly).complete("1", NOW, ZONE)

        assertEquals(once, once.complete("1", NOW.plusMillis(300), ZONE))
        assertEquals(due("2026-03-08"), once.single().remindFrom)
    }

    @Test
    fun `a later completion counts again`() {
        val once = listOf(weekly).complete("1", NOW, ZONE)

        val twice = once.complete("1", NOW.plusSeconds(60), ZONE)

        assertEquals(due("2026-03-15"), twice.single().remindFrom)
    }

    @Test
    fun `deleting keeps a marker that is not shown`() {
        val tasks = listOf(task()).delete("1", NOW)

        assertEquals(NOW, tasks.single().deletedAt)
        assertEquals(NOW, tasks.single().updatedAt)
        assertEquals(emptyList<Any>(), tasks.visible())
    }

    @Test
    fun `open tasks come first, ordered by their due date`() {
        val done = task(id = "done", remindFrom = due("2026-01-01")).copy(doneAt = NOW)
        val later = task(id = "later", deadline = due("2026-04-01"))
        val sooner = task(id = "sooner", remindFrom = due("2026-03-05"))

        assertEquals(listOf("sooner", "later", "done"), listOf(done, later, sooner).visible().map { it.id })
    }

    @Test
    fun `saving without id adds a task`() {
        val tasks = listOf(task()).save(null, task().toDraft().copy(title = "neu"), NOW)

        assertEquals(listOf("Blumen gießen", "neu"), tasks.map { it.title })
    }
}
