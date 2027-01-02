package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Priority
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DraftChangesTest {
    private fun subtask(
        id: String,
        title: String = id,
    ) = SubtaskDraft(id = id, title = title)

    private val original =
        TaskDraft(due("2026-03-01"), title = "alt", subtasks = listOf(subtask("a"), subtask("b")))

    private fun saved(
        draft: TaskDraft,
        current: TaskDraft,
    ) = draft.changesOnto(original, current)

    @Test
    fun `only edited fields win over what changed meanwhile`() {
        val current = original.copy(title = "vom PC", priority = Priority.MUST, deadline = due("2026-03-09"))

        val result = saved(original.copy(notes = "neu"), current)

        assertEquals(current.copy(notes = "neu"), result)
        assertEquals("hier", saved(original.copy(title = "hier"), current).title)
    }

    @Test
    fun `dates and repetition are taken together from one side`() {
        val current = original.copy(deadline = due("2026-03-02"), repeat = RepeatDraft("2"))

        val moved = saved(original.copy(remindFrom = due("2026-03-05")), current)

        assertEquals(original.copy(remindFrom = due("2026-03-05")), moved)
        assertEquals(current.copy(notes = "neu"), saved(original.copy(notes = "neu"), current))
    }

    /**
     * Erwartet je Zelle, woher Daten und Wiederholung kommen: O beim Öffnen, E Editor,
     * A anderswo, N nächste Runde.
     */
    private class Row(
        val editor: String,
        val other: String,
        val open: String,
        val recurringDone: String,
        val onceDone: String,
    )

    @Test
    fun `dates and repetition for every combination of changes`() {
        // Was der Editor und was anderswo geändert wurde: d Daten, r Wiederholung.
        val rows =
            listOf(
                Row("", "", "OO", "NO", "OO"),
                Row("", "d", "AO", "NO", "AO"),
                Row("", "r", "OA", "NA", "NA"),
                Row("", "dr", "AA", "NA", "NA"),
                Row("d", "", "EO", "NO", "EO"),
                Row("d", "d", "EO", "NO", "EO"),
                Row("d", "r", "EO", "NA", "NA"),
                Row("d", "dr", "EO", "NA", "NA"),
                Row("r", "", "OE", "NE", "OE"),
                Row("r", "d", "OE", "NE", "OE"),
                Row("r", "r", "OE", "NE", "NE"),
                Row("r", "dr", "OE", "NE", "NE"),
                Row("dr", "", "EE", "NE", "EE"),
                Row("dr", "d", "EE", "NE", "EE"),
                Row("dr", "r", "EE", "NE", "NE"),
                Row("dr", "dr", "EE", "NE", "NE"),
            )

        rows.forEach {
            check(it, recurring = true, done = false, expected = it.open)
            check(it, recurring = false, done = false, expected = it.open)
            check(it, recurring = true, done = true, expected = it.recurringDone)
            check(it, recurring = false, done = true, expected = it.onceDone)
        }
    }

    private fun check(
        row: Row,
        recurring: Boolean,
        done: Boolean,
        expected: String,
    ) {
        val dates = mapOf('O' to "2026-03-01", 'E' to "2026-03-05", 'A' to "2026-03-03", 'N' to "2026-03-08")
        val repeats =
            mapOf(
                'O' to RepeatDraft("1").takeIf { recurring },
                'E' to RepeatDraft("2"),
                'A' to RepeatDraft("3"),
            )

        fun draft(
            date: Char,
            repeat: Char,
        ) = due(dates.getValue(date)).let { TaskDraft(it, deadline = it, repeat = repeats.getValue(repeat)) }

        fun changed(
            changes: String,
            by: Char,
        ) = draft(if ('d' in changes) by else 'O', if ('r' in changes) by else 'O')

        val opened = changed("", 'O')
        var current = changed(row.other, 'A')
        if (done) {
            // Erledigen rückt nur Wiederkehrendes auf die nächste Runde.
            val next = draft('N', 'O')
            if (current.repeat != null) current = current.copy(remindFrom = next.remindFrom, deadline = next.deadline)
            current = current.copy(doneAt = NOW)
        }

        val result = changed(row.editor, 'E').changesOnto(opened, current)

        assertEquals(
            draft(expected[0], expected[1]).copy(doneAt = current.doneAt),
            result,
            "Editor '${row.editor}', anderswo '${row.other}', wiederkehrend $recurring, erledigt $done",
        )
    }

    @Test
    fun `an earlier completion does not take back new dates`() {
        val done = original.copy(repeat = RepeatDraft("1"), doneAt = NOW)
        val moved = done.copy(remindFrom = due("2026-03-05"))

        assertEquals(moved, moved.changesOnto(done, done))
    }

    @Test
    fun `subtasks are combined one by one`() {
        val current = original.copy(subtasks = listOf(subtask("a", "vom PC"), subtask("b"), subtask("c")))
        val draft = original.copy(subtasks = listOf(subtask("a").copy(early = true), subtask("d")))

        val result = saved(draft, current)

        assertEquals(listOf(subtask("a", "vom PC").copy(early = true), subtask("c"), subtask("d")), result.subtasks)
    }

    @Test
    fun `an edited subtask survives its removal, an untouched one does not`() {
        val current = original.copy(subtasks = emptyList())
        val draft = original.copy(subtasks = listOf(subtask("a", "hier"), subtask("b")))

        assertEquals(listOf(subtask("a", "hier")), saved(draft, current).subtasks)
    }

    @Test
    fun `a task deleted meanwhile comes back only if it was edited`() {
        val deleted = listOf(task().copy(deletedAt = NOW))
        val draft = task().toDraft()

        assertEquals(deleted, deleted.save("1", draft, NOW, draft))

        val revived = deleted.save("1", draft.copy(title = "doch"), NOW, draft).single()
        assertNull(revived.deletedAt)
        assertEquals("doch", revived.title)
        assertNotNull(revived.updatedAt)
    }

    @Test
    fun `the state at opening survives the end of the process`() {
        val opened = original.copy(doneAt = NOW)
        val editor = Editor("1", opened.copy(title = "neu"), original = opened)

        assertEquals(editor, restoreEditor(editor.toSaved()))
    }
}
