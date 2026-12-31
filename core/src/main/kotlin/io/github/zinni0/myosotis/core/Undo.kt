package io.github.zinni0.myosotis.core

import java.time.Instant

/** So viele Aktionen lassen sich je Aufgabe nacheinander zurücknehmen. */
private const val UNDO_DEPTH = 10

/** Merkt sich [before], damit sich die Aktion zurücknehmen lässt. Gespeichert, übersteht also einen Neustart. */
internal fun Task.remembering(before: Task): Task = copy(undo = before.limited(UNDO_DEPTH))

private fun Task.limited(depth: Int): Task = copy(undo = if (depth <= 1) null else undo?.limited(depth - 1))

/** Nimmt die letzte Aktion zurück: Erledigen oder "Heute nicht". */
fun Task.undoLast(at: Instant): Task = undo?.let { restore(it, at) } ?: this

/** Ob die letzte Aktion "Heute nicht" war. */
val Task.canUndoSkip: Boolean get() = notBefore != null && undo != null && undo.notBefore != notBefore

/** Erledigtes ohne gemerkten Stand lässt sich nur öffnen, wenn es sich nicht wiederholt. */
val Task.canReopen: Boolean get() = doneAt != null && (roundBefore() != null || repeat == null)

/** Nimmt die letzte Erledigung zurück, samt allem, was danach kam. */
fun Task.reopen(at: Instant): Task {
    if (!canReopen) return this
    val before = roundBefore() ?: return copy(doneAt = null, updatedAt = at)
    return restore(before, at)
}

private fun Task.roundBefore(): Task? = generateSequence(undo) { it.undo }.firstOrNull { it.doneAt != doneAt }

/** Nur, was eine Aktion ändert. Titel, Notizen, Stufe und Tage bleiben, wie sie jetzt sind. */
private fun Task.restore(
    before: Task,
    at: Instant,
): Task =
    copy(
        remindFrom = before.remindFrom,
        deadline = before.deadline,
        repeat = before.repeat,
        notBefore = before.notBefore,
        doneAt = before.doneAt,
        postponements = before.postponements,
        missed = before.missed,
        // Seit der Aktion Hinzugefügtes bleibt.
        subtasks = before.subtasks + subtasks.filter { added -> before.subtasks.none { it.id == added.id } },
        undo = before.undo,
        updatedAt = at,
    )
