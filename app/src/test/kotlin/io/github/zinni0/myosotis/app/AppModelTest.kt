package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.TaskStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class AppModelTest {
    @TempDir
    lateinit var directory: Path

    private val model by lazy {
        AppModel(TaskRepository(TaskStore(directory.resolve("tasks.json"))), { NOW }, { ZONE })
    }

    private val state get() = model.state.value

    private fun addTask(title: String) {
        model.add()
        model.change(state.editor!!.draft.copy(title = title))
        model.save()
    }

    @Test
    fun `a task can be added, edited, completed and deleted`() {
        addTask("neu")
        val id = state.tasks.single().id
        assertNull(state.editor)

        model.edit(id)
        model.change(state.editor!!.draft.copy(title = "anders"))
        model.save()
        assertEquals("anders", state.tasks.single().title)

        model.complete(id)
        assertEquals(NOW, state.tasks.single().doneAt)

        model.edit(id)
        model.delete()
        assertEquals(emptyList<Any>(), state.tasks)
        assertNull(state.editor)
    }

    @Test
    fun `invalid input keeps the editor open and shows errors`() {
        addTask("")

        assertEquals(true, state.editor?.showErrors)
        assertEquals(emptyList<Any>(), state.tasks)
    }

    @Test
    fun `an unreadable file is shown as problem`() {
        directory.resolve("tasks.json").writeText("kaputt")

        model.refresh()

        assertEquals(Problem.UNREADABLE, state.problem)
    }

    @Test
    fun `the draft survives a refresh`() {
        model.add()

        model.refresh()

        assertNotNull(state.editor)
    }
}
