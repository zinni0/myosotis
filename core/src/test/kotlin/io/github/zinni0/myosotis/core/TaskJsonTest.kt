package io.github.zinni0.myosotis.core

import kotlinx.serialization.SerializationException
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
            priority = Priority.MUST,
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
            "\"priority\": 5",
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

        assertEquals(Priority.NORMAL, read.priority)
        assertEquals("", read.notes)
        assertEquals(emptyList<Postponement>(), read.postponements)
    }

    @Test
    fun `former priority names stay readable`() {
        val read = { value: String ->
            TaskJson.decode(document("""{$minimal, "priority": $value}""")).single().priority
        }

        assertEquals(Priority.MUST, read("\"high\""))
        assertEquals(Priority.NORMAL, read("\"medium\""))
        assertEquals(Priority.LATER, read("\"low\""))
        assertEquals(Priority.SOMEDAY, read("1"))
        listOf("0", "6", "\"urgent\"", "\"5\"", "{}").forEach {
            assertThrows(SerializationException::class.java, { read(it) }, it)
        }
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
    fun `absurd years and intervals are rejected`() {
        val repeat = { interval: Int -> """"repeat": {"interval": $interval, "unit": "days", "basis": "scheduled"}""" }
        listOf(
            minimal.replace("2026-03-01\"}", "1969-12-31\"}"),
            minimal.replace("2026-03-01\"}", "+10000-01-01\"}"),
            minimal.replace("2026-03-01\"}", "-999999999-01-01\"}"),
            """$minimal, "deadline": {"date": "+999999999-12-31"}""",
            """$minimal, "doneAt": "1969-12-31T23:59:59Z"""",
            """$minimal, "deletedAt": "+1000000000-12-31T23:59:59Z"""",
            "$minimal, ${repeat(Repeat.MAX_INTERVAL + 1)}",
            "$minimal, ${repeat(0)}",
        ).forEach {
            assertThrows(SerializationException::class.java, { TaskJson.decode(document("{$it}")) }, it)
        }
    }

    @Test
    fun `values out of range are not written`() {
        listOf(
            task(remindFrom = due("+10000-01-01")),
            task(deadline = due("1969-12-31")),
            task().copy(doneAt = Instant.parse("+10000-01-01T00:00:00Z")),
        ).forEach {
            assertThrows(SerializationException::class.java) { TaskJson.encode(listOf(it)) }
        }
    }

    @Test
    fun `limits themselves are accepted`() {
        val tasks =
            listOf(
                task(
                    remindFrom = due("1970-01-01"),
                    deadline = due("9999-12-31"),
                    repeat = Repeat(Repeat.MAX_INTERVAL, RepeatUnit.DAYS, RepeatBasis.SCHEDULED),
                ),
            )

        assertEquals(tasks, TaskJson.decode(TaskJson.encode(tasks)))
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

    @Test
    fun `a newer version is told apart from damage`() {
        listOf("""{"version":2,"tasks":[]}""", """{"version":2,"tasks":[],"neu":1}""").forEach {
            assertThrows(NewerFormatException::class.java) { TaskJson.decode(it) }
        }
        assertThrows(SerializationException::class.java) { TaskJson.decode("""{"version":1,"tasks":[],"neu":1}""") }
    }
}
