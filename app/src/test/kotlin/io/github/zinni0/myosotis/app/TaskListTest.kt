package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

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
        assertEquals(emptyList<Any>(), tasks.visible(due("2026-03-02").date))
    }

    @Test
    fun `due tasks come first by need, then later ones by date, then done ones`() {
        val today = due("2026-03-02").date
        val done = task(id = "done", remindFrom = due("2026-01-01")).copy(doneAt = NOW)
        val later = task(id = "later", remindFrom = due("2026-04-01"))
        val soon = task(id = "soon", remindFrom = due("2026-03-05"))
        val fresh = task(id = "fresh", remindFrom = due("2026-03-02"))
        val missed = task(id = "missed", remindFrom = due("2026-02-20"))

        val visible = listOf(done, later, soon, fresh, missed).visible(today)

        assertEquals(listOf("missed", "fresh", "soon", "later", "done"), visible.map { it.id })
    }

    @Test
    fun `tasks impossible today follow the possible ones`() {
        // Der 2. März 2026 ist ein Montag.
        val today = due("2026-03-02").date
        val weekend = task(id = "weekend", remindFrom = due("2026-02-01")).copy(days = setOf(DayOfWeek.SATURDAY))
        val fresh = task(id = "fresh", remindFrom = due("2026-03-02"))
        val later = task(id = "later", remindFrom = due("2026-03-03"))

        assertEquals(listOf("fresh", "weekend", "later"), listOf(later, weekend, fresh).visible(today).map { it.id })
    }

    @Test
    fun `the latest done task comes first`() {
        val older = task(id = "older").copy(doneAt = NOW.minusSeconds(60))
        val newer = task(id = "newer").copy(doneAt = NOW)

        assertEquals(listOf("newer", "older"), listOf(older, newer).visible(due("2026-03-02").date).map { it.id })
    }

    @Test
    fun `saving without id adds a task`() {
        val tasks = listOf(task()).save(null, task().toDraft().copy(title = "neu"), NOW)

        assertEquals(listOf("Pflanzen gießen", "neu"), tasks.map { it.title })
    }
}
