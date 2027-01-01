package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.PostponedField
import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import io.github.zinni0.myosotis.core.Subtask
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

class TaskDraftTest {
    private val valid = newDraft(due("2026-03-01").date).copy(title = "a")
    private val monthly = Repeat(1, RepeatUnit.MONTHS, RepeatBasis.SCHEDULED, monthDay = 31)

    @Test
    fun `a title is required`() {
        assertEquals(setOf(DraftError.TITLE_MISSING), valid.copy(title = "  ").errors())
        assertEquals(emptySet<DraftError>(), valid.errors())
    }

    @Test
    fun `remind from must not be after the deadline`() {
        val late = setOf(DraftError.DEADLINE_BEFORE_REMIND_FROM)

        assertEquals(late, valid.copy(deadline = due("2026-02-28")).errors())
        assertEquals(
            late,
            valid.copy(remindFrom = due("2026-03-01", "10:00"), deadline = due("2026-03-01", "09:00")).errors(),
        )
        assertEquals(emptySet<DraftError>(), valid.copy(deadline = due("2026-03-01")).errors())
        assertEquals(
            emptySet<DraftError>(),
            valid.copy(remindFrom = due("2026-03-01", "18:00"), deadline = due("2026-03-01")).errors(),
        )
    }

    @Test
    fun `the interval must be within the limit`() {
        listOf("", "0", "-1", "x", "${Repeat.MAX_INTERVAL + 1}", "99999999999").forEach {
            assertEquals(setOf(DraftError.INTERVAL_INVALID), valid.copy(repeat = RepeatDraft(it)).errors(), it)
        }
        assertEquals(emptySet<DraftError>(), valid.copy(repeat = RepeatDraft("${Repeat.MAX_INTERVAL}")).errors())
    }

    @Test
    fun `a new task takes over the input`() {
        val created = valid.copy(title = " a ", repeat = RepeatDraft("2")).createTask(NOW)

        assertEquals("a", created.title)
        assertEquals(2, created.repeat?.interval)
        assertEquals(NOW, created.updatedAt)
    }

    @Test
    fun `at least one day must be possible`() {
        assertEquals(setOf(DraftError.DAYS_MISSING), valid.copy(days = emptySet()).errors())
    }

    @Test
    fun `only a restriction of the days is stored`() {
        assertEquals(emptySet<DayOfWeek>(), valid.createTask(NOW).days)

        val edited = task().edit(task().toDraft().copy(days = setOf(DayOfWeek.MONDAY)), NOW)

        assertEquals(setOf(DayOfWeek.MONDAY), edited.days)
        assertEquals(NOW, edited.updatedAt)
        assertEquals(setOf(DayOfWeek.MONDAY), edited.toDraft().days)
    }

    @Test
    fun `subtasks keep their check until the kind changes`() {
        val checked = Subtask(id = "s", title = "Kakteen", doneAt = NOW)
        val task = task().copy(subtasks = listOf(checked))
        val draft = task.toDraft()

        assertEquals(task, task.edit(draft, NOW))

        val changed = draft.copy(subtasks = listOf(draft.subtasks[0].copy(kind = SubtaskKind.ONCE)))
        assertEquals(
            null,
            task
                .edit(changed, NOW)
                .subtasks
                .single()
                .doneAt,
        )
    }

    @Test
    fun `subtasks without title are dropped, bad intervals are reported`() {
        val draft = valid.copy(subtasks = listOf(SubtaskDraft(title = " ")))
        assertEquals(emptyList<Subtask>(), draft.createTask(NOW).subtasks)

        val bad = SubtaskDraft(title = "a", kind = SubtaskKind.OWN_RHYTHM, interval = "0")
        assertEquals(setOf(DraftError.SUBTASK_INTERVAL_INVALID), valid.copy(subtasks = listOf(bad)).errors())
    }

    @Test
    fun `an unchanged draft leaves the task alone`() {
        val task = task(deadline = due("2026-03-31"), repeat = monthly)

        assertEquals(task, task.edit(task.toDraft(), NOW))
    }

    @Test
    fun `other changes set updatedAt and keep the month day`() {
        val task = task(repeat = monthly)

        val edited = task.edit(task.toDraft().copy(notes = "neu"), NOW)

        assertEquals(NOW, edited.updatedAt)
        assertEquals(31, edited.repeat?.monthDay)
        assertEquals(emptyList<Any>(), edited.postponements)
    }

    @Test
    fun `ending a repetition leaves the task open`() {
        val task = task(repeat = monthly).copy(doneAt = NOW)

        val edited = task.edit(task.toDraft().copy(repeat = null), NOW)

        assertEquals(null, edited.doneAt)
        assertEquals(false, edited.isDone)
    }

    @Test
    fun `a finished task stays finished when edited`() {
        val task = task().copy(doneAt = NOW)

        assertEquals(NOW, task.edit(task.toDraft().copy(notes = "neu"), NOW).doneAt)
    }

    @Test
    fun `moving a date later records a postponement and drops the month day`() {
        val task = task(repeat = monthly)

        val edited = task.edit(task.toDraft().copy(remindFrom = due("2026-04-30")), NOW)

        assertEquals(listOf(PostponedField.REMIND_FROM), edited.postponements.map { it.field })
        assertEquals(null, edited.repeat?.monthDay)
        assertEquals(NOW, edited.updatedAt)
    }
}
