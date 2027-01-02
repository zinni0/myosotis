package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.ui.ListActions
import io.github.zinni0.myosotis.app.ui.subtaskCheck
import io.github.zinni0.myosotis.app.ui.taskCheck
import io.github.zinni0.myosotis.core.Subtask
import io.github.zinni0.myosotis.core.SubtaskState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RowCheckTest {
    private val calls = mutableListOf<String>()
    private val actions =
        ListActions(
            edit = { calls += "edit $it" },
            done = { calls += "done $it" },
            reopen = { calls += "reopen ${it.id}" },
            checkSubtask = { task, subtask -> calls += "check $task $subtask" },
            uncheckSubtask = { task, subtask -> calls += "uncheck $task $subtask" },
        )

    private fun line(
        state: SubtaskState,
        canCheck: Boolean = true,
    ) = SubtaskLine(Subtask(id = "a", title = "Balkon"), state, canCheck, again = null)

    @Test
    fun `tapping an open task completes it`() {
        val check = taskCheck(task(), checked = false, actions)
        check.toggle()

        assertTrue(check.enabled)
        assertEquals(listOf("done 1"), calls)
    }

    @Test
    fun `tapping a done task reopens it`() {
        val check = taskCheck(task().copy(doneAt = NOW), checked = true, actions)
        check.toggle()

        assertTrue(check.enabled)
        assertEquals(listOf("reopen 1"), calls)
    }

    @Test
    fun `a done task that cannot be reopened is disabled`() {
        assertFalse(taskCheck(task(), checked = true, actions).enabled)
    }

    @Test
    fun `tapping a subtask checks and unchecks it`() {
        subtaskCheck("1", line(SubtaskState.DUE), actions).toggle()
        subtaskCheck("1", line(SubtaskState.CHECKED, canCheck = false), actions).toggle()

        assertEquals(listOf("check 1 a", "uncheck 1 a"), calls)
    }

    @Test
    fun `a subtask that cannot be checked yet is disabled`() {
        assertFalse(subtaskCheck("1", line(SubtaskState.AHEAD, canCheck = false), actions).enabled)
    }
}
