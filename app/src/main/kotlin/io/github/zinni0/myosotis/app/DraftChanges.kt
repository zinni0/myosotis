package io.github.zinni0.myosotis.app

/**
 * Nur was sich gegenüber [original], dem Stand beim Öffnen des Editors, geändert hat, auf den
 * heutigen Stand [current] angewandt. So bleibt, was der Abgleich inzwischen geändert hat.
 */
fun TaskDraft.changesOnto(
    original: TaskDraft,
    current: TaskDraft,
): TaskDraft {
    fun <T> pick(field: TaskDraft.() -> T): T = if (field() == original.field()) current.field() else field()
    // Der Terminstand gehört zusammen wie beim Zusammenführen, sonst entstünden Mischzustände.
    val schedule = pick { Triple(remindFrom, deadline, repeat) }
    // Eine Erledigung gewinnt: Ihre Daten gehören schon zur nächsten Runde. Einmalige bekommen keine.
    val done = current.doneAt
    val newlyDone = done != null && (original.doneAt == null || done > original.doneAt)
    val completed = current.repeat != null && newlyDone
    return TaskDraft(
        remindFrom = if (completed) current.remindFrom else schedule.first,
        title = pick { title },
        notes = pick { notes },
        priority = pick { priority },
        days = pick { days },
        deadline = if (completed) current.deadline else schedule.second,
        repeat = if (completed) pick { repeat } else schedule.third,
        subtasks = subtaskChanges(original.subtasks, subtasks, current.subtasks),
        doneAt = done,
    )
}

/** Bearbeiten gewinnt gegen Entfernen, wie beim Zusammenführen. */
private fun subtaskChanges(
    original: List<SubtaskDraft>,
    edited: List<SubtaskDraft>,
    current: List<SubtaskDraft>,
): List<SubtaskDraft> {
    val before = original.associateBy { it.id }
    val mine = edited.associateBy { it.id }
    val present = current.map { it.id }.toSet()
    val kept =
        current.mapNotNull { theirs ->
            val old = before[theirs.id]
            val new = mine[theirs.id]
            when {
                new == null -> theirs.takeIf { it != old }
                old == null -> new
                else -> new.changesOnto(old, theirs)
            }
        }
    // Neue, und bearbeitete, die inzwischen entfernt wurden.
    return kept + edited.filter { it.id !in present && it != before[it.id] }
}

private fun SubtaskDraft.changesOnto(
    original: SubtaskDraft,
    current: SubtaskDraft,
): SubtaskDraft {
    // Art und Rhythmus gehören zusammen.
    val sameKind = kind == original.kind && interval == original.interval && unit == original.unit
    val source = if (sameKind) current else this
    return source.copy(
        title = if (title == original.title) current.title else title,
        early = if (early == original.early) current.early else early,
    )
}
