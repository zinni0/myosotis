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

    @Test
    fun `a completion in between keeps the dates of the next round`() {
        val current = original.copy(remindFrom = due("2026-03-08"), deadline = due("2026-03-09"), doneAt = NOW)

        val result = saved(original.copy(repeat = RepeatDraft("2")), current)

        assertEquals(current.copy(repeat = RepeatDraft("2")), result)
    }

    @Test
    fun `an earlier completion does not take back new dates`() {
        val done = original.copy(doneAt = NOW)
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
