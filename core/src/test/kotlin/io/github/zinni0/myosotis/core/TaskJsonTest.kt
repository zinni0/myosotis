package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class TaskJsonTest {
    private val now = Instant.parse("2026-03-02T10:15:30.123Z")

    private val full =
        task(
            remindFrom = due("2026-03-01"),
            deadline = due("2026-03-31", "18:30"),
            priority = Priority.HIGH,
            repeat = Repeat(2, RepeatUnit.MONTHS, RepeatBasis.COMPLETION),
        ).copy(
            notes = "Zeile 1\nZeile \"2\"",
            postponements =
                listOf(Postponement(now, PostponedField.DEADLINE, due("2026-03-20"), due("2026-03-31", "18:30"))),
            doneAt = now,
            deletedAt = now,
        )

    private fun document(task: String) = """{"version": 1, "tasks": [$task]}"""

    private val minimal =
        """"id": "a", "title": "t", "remindFrom": {"date": "2026-03-01"}, "updatedAt": "2026-03-01T00:00:00Z""""

    @Test
    fun `all fields survive writing and reading`() {
        val tasks = listOf(full, task())

        assertEquals(tasks, TaskJson.decode(TaskJson.encode(tasks)))
    }

    @Test
    fun `values are written as readable text`() {
        val text = TaskJson.encode(listOf(full))

        listOf(
            "\"version\": 1",
            "\"priority\": \"high\"",
            "\"time\": \"18:30\"",
            "\"basis\": \"completion\"",
            "\"field\": \"deadline\"",
            "\"updatedAt\": \"2026-01-01T00:00:00Z\"",
        ).forEach { assertTrue(it in text, it) }
    }

    @Test
    fun `absent values are omitted`() {
        assertFalse("deadline" in TaskJson.encode(listOf(task())))
    }

    @Test
    fun `missing optional fields get defaults`() {
        val read = TaskJson.decode(document("{$minimal}")).single()

        assertEquals(Priority.MEDIUM, read.priority)
        assertEquals("", read.notes)
        assertEquals(emptyList<Postponement>(), read.postponements)
    }

    @Test
    fun `invalid content is rejected`() {
        listOf(
            "kein json",
            """{"version": 2, "tasks": []}""",
            document("""{$minimal, "color": "red"}"""),
            document("""{$minimal, "doneAt": "gestern"}"""),
            document("""{$minimal, "repeat": {"interval": 0, "unit": "days", "basis": "scheduled"}}"""),
        ).forEach {
            assertThrows(IllegalArgumentException::class.java, { TaskJson.decode(it) }, it)
        }
    }

    @Test
    fun `new tasks get distinct ids`() {
        val first = Task(title = "a", remindFrom = due("2026-03-01"), updatedAt = now)
        val second = Task(title = "a", remindFrom = due("2026-03-01"), updatedAt = now)

        assertFalse(first.id == second.id)
    }

    @Test
    fun `only tasks without repetition can be done`() {
        assertFalse(task().isDone)
        assertTrue(task().copy(doneAt = now).isDone)
        assertFalse(full.isDone)
    }
}
