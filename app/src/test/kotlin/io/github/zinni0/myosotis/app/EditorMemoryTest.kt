package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EditorMemoryTest {
    @Test
    fun `foreign content is ignored`() {
        val valid = Editor(null, newDraft(due("2026-03-01").date)).toSaved()

        listOf(
            null,
            "text",
            42,
            emptyMap<String, String>(),
            mapOf("title" to 1),
            valid + ("title" to 1),
            valid - "title",
            valid - "remindDate",
            valid + ("remindDate" to "morgen"),
            valid + ("priority" to "URGENT"),
            valid + ("subtasks" to "3"),
            valid + ("days" to "MONTAG"),
            valid + ("interval" to "1"),
        ).forEach { assertNull(restoreEditor(it), it.toString()) }
    }

    @Test
    fun `an editor survives saving and restoring`() {
        val bare = Editor(null, newDraft(due("2026-03-01").date))
        val full =
            Editor(
                id = "1",
                draft =
                    bare.draft.copy(
                        remindFrom = due("2026-03-01", "08:30"),
                        title = "a",
                        notes = "b",
                        deadline = due("2026-03-02", "10:00"),
                        repeat = RepeatDraft(""),
                        subtasks = listOf(SubtaskDraft("s", "Kakteen", SubtaskKind.OWN_RHYTHM, "2", early = false)),
                        days = setOf(java.time.DayOfWeek.MONDAY),
                    ),
                showErrors = true,
            )

        listOf(bare, full).forEach { assertEquals(it, restoreEditor(it.toSaved())) }
    }
}
