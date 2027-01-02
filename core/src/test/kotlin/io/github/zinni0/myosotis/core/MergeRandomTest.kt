package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

/** Zufällige Aktionen auf zwei Geräten, mit festem Startwert wiederholbar. */
class MergeRandomTest {
    private val zone = ZoneOffset.UTC
    private val start = Instant.parse("2027-01-04T10:00:00Z")
    private val initial =
        task(due("2027-01-04"), repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.SCHEDULED))
            .copy(
                subtasks =
                    listOf(
                        Subtask(id = "a", title = "A"),
                        Subtask(id = "b", title = "B", rhythm = Rhythm(2, RepeatUnit.WEEKS)),
                        Subtask(id = "c", title = "C", once = true),
                    ),
            )

    private fun Task.act(
        random: Random,
        at: Instant,
    ): Task {
        val id = listOf("a", "b", "c").random(random)
        return when (random.nextInt(8)) {
            0 -> checkSubtask(id, at, zone)
            1 -> uncheckSubtask(id, at)
            2 -> complete(at, zone)
            3 -> skipToday(at, at.atZone(zone).toLocalDate())
            4 -> undoLast(at)
            5 -> copy(title = "Titel $id", updatedAt = at)
            6 -> copy(subtasks = subtasks.filter { it.id != id }, undo = null, updatedAt = at)
            else -> copy(subtasks = subtasks.map { if (it.id == id) it.copy(title = "neu") else it }, updatedAt = at)
        }
    }

    private fun Task.actions(
        random: Random,
        from: Instant,
    ): Task = (1..random.nextInt(1, 4)).fold(this) { task, n -> task.act(random, from.plusSeconds(n * 60L)) }

    @Test
    fun `merging is symmetric and stable`() {
        val random = Random(1)
        repeat(5000) { run ->
            val base = listOf(initial.actions(random, start))
            val local = listOf(base.single().actions(random, start.plusSeconds(600)))
            val remote = listOf(base.single().actions(random, start.plusSeconds(630)))

            val result = merge(base, local, remote, zone)

            assertEquals(result, merge(base, remote, local, zone), "Symmetrie, Lauf $run")
            assertEquals(result, merge(base, result, remote, zone), "Stabilität remote, Lauf $run")
            assertEquals(result, merge(base, result, local, zone), "Stabilität local, Lauf $run")
            assertEquals(result, TaskJson.decode(TaskJson.encode(result)))
        }
    }
}
