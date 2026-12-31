package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.TaskStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeText

class AppModelTest {
    @TempDir
    lateinit var directory: Path

    private val alarms = FakeAlarms()
    private val setting =
        object : WeeksSetting {
            override var weeks: Int? = null
        }

    private val editorMemory =
        object : EditorMemory {
            override var editor: Editor? = null
        }

    private val model by lazy { newModel() }

    private fun newModel(): AppModel {
        val repository = TaskRepository(TaskStore(directory.resolve("tasks.json")))
        val reminders = ReminderScheduling(repository, alarms, FakeNotifications(), FakeMemory(), { ZONE })
        return AppModel(repository, { NOW }, { ZONE }, reminders, setting, editorMemory)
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
    fun `alarms follow the tasks`() {
        addTask("neu")
        val id = state.tasks.single().id
        assertEquals(setOf(id), alarms.set.keys)

        model.complete(id)

        assertEquals(emptySet<String>(), alarms.set.keys)
    }

    @Test
    fun `postponements are counted for the chosen weeks`() {
        addTask("neu")
        model.edit(state.tasks.single().id)
        model.change(state.editor!!.draft.copy(remindFrom = due("2026-03-09")))
        model.save()
        assertEquals(1, state.postponements(state.tasks.single()))

        model.selectWeeks(12)

        assertEquals(12, state.weeks)
        assertEquals(12, setting.weeks)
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
    fun `the draft survives the end of the process`() {
        model.add()
        model.change(state.editor!!.draft.copy(title = "halb fertig"))

        assertEquals(state.editor, newModel().state.value.editor)

        model.close()
        assertNull(newModel().state.value.editor)
    }

    @Test
    fun `a passing read error keeps the draft`() {
        model.add()
        val file = directory.resolve("tasks.json")
        file.writeText("kaputt")
        model.refresh()
        assertNotNull(state.editor)
        assertEquals(Problem.UNREADABLE, state.problem)

        file.deleteExisting()
        model.refresh()
        assertNull(state.problem)
        assertNotNull(state.editor)
    }

    @Test
    fun `the draft survives a refresh`() {
        model.add()

        model.refresh()

        assertNotNull(state.editor)
    }
}
