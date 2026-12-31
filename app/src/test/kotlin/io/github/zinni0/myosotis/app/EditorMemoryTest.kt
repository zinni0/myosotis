package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EditorMemoryTest {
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
                    ),
                showErrors = true,
            )

        listOf(bare, full).forEach { assertEquals(it, restoreEditor(it.toSaved())) }
    }
}
