package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** [DUE] ist dran, [AHEAD] noch nicht, [CHECKED] in dieser Runde oder heute abgehakt. */
enum class SubtaskState { DUE, AHEAD, CHECKED }

/** Wann ein Unterpunkt mit eigenem Rhythmus wieder dran ist, sonst `null`. */
fun Subtask.dueAgain(zone: ZoneId): LocalDate? {
    val last = doneAt?.atZone(zone)?.toLocalDate() ?: return null
    return rhythm?.let { last.plus(it.interval.toLong(), it.unit.chronoUnit) }
}

fun Task.stateOf(
    subtask: Subtask,
    today: LocalDate,
    zone: ZoneId,
): SubtaskState {
    val last = subtask.doneAt?.atZone(zone)?.toLocalDate()
    if (last == null) {
        return if (subtask.dueSince != null || startDate <= today) SubtaskState.DUE else SubtaskState.AHEAD
    }
    val again = subtask.dueAgain(zone)
    return when {
        again == null || last >= today -> SubtaskState.CHECKED
        again <= today -> SubtaskState.DUE
        else -> SubtaskState.AHEAD
    }
}

fun Task.canCheck(
    subtask: Subtask,
    today: LocalDate,
    zone: ZoneId,
): Boolean =
    isOpen &&
        when (stateOf(subtask, today, zone)) {
            SubtaskState.DUE -> true
            SubtaskState.AHEAD -> subtask.early
            SubtaskState.CHECKED -> false
        }

/** War es der letzte fällige Unterpunkt einer anstehenden Aufgabe, ist die Runde damit erledigt. */
fun Task.checkSubtask(
    id: String,
    at: Instant,
    zone: ZoneId,
): Task {
    val today = at.atZone(zone).toLocalDate()
    val subtask = subtasks.find { it.id == id } ?: return this
    if (!canCheck(subtask, today, zone)) return this
    val wasDue = stateOf(subtask, today, zone) == SubtaskState.DUE
    val remaining =
        if (subtask.once) {
            subtasks - subtask
        } else {
            subtasks.map {
                if (it.id ==
                    id
                ) {
                    it.copy(doneAt = at, previousDoneAt = it.doneAt, carried = false, missed = 0, dueSince = null)
                } else {
                    it
                }
            }
        }
    val checked =
        copy(subtasks = remaining, updatedAt = at).recordMissed(at, missedRounds(subtask, today, zone), id)
    val roundDone = wasDue && checked.isRoundDone(today, zone)
    val result = if (roundDone) checked.complete(at, zone) else checked
    // Eine Aktion, "Rückgängig" nimmt Haken und Runde zusammen zurück.
    return result.remembering(this)
}

/** Die Runde hat begonnen und kein Unterpunkt ist mehr dran. */
internal fun Task.isRoundDone(
    today: LocalDate,
    zone: ZoneId,
): Boolean = startDate <= today && subtasks.none { stateOf(it, today, zone) == SubtaskState.DUE }

/** Nimmt nur den Haken dieses Unterpunkts zurück. */
fun Task.uncheckSubtask(
    id: String,
    at: Instant,
): Task {
    val current = subtasks.find { it.id == id }?.takeIf { it.doneAt != null } ?: return this
    val before =
        generateSequence(undo) { it.undo }
            .firstNotNullOfOrNull { state -> state.subtasks.find { it.id == id && it.doneAt != current.doneAt } }
            ?: current.copy(doneAt = current.previousDoneAt, previousDoneAt = null)
    return copy(
        subtasks = subtasks.map { if (it.id == id) before else it },
        missed = missed.filterNot { it.subtaskId == id && it.at == current.doneAt },
        updatedAt = at,
    ).remembering(this)
}

/** Schnell hinzugefügte Unterpunkte sind einmalig. */
fun Task.addSubtask(
    title: String,
    at: Instant,
): Task {
    if (title.isBlank()) return this
    val added = Subtask(title = title.trim(), once = true, addedAt = at)
    return copy(subtasks = subtasks + added, updatedAt = at)
}

/** Vor der nächsten Runde: Haken ohne eigenen Rhythmus sind wieder leer, Offenes ist vermerkt. */
internal fun Task.closeRound(
    today: LocalDate,
    zone: ZoneId,
): List<Subtask> =
    subtasks.map {
        val state = stateOf(it, today, zone)
        val open = state == SubtaskState.DUE
        val closed = it.copy(carried = open)
        when {
            it.rhythm == null -> {
                val missed =
                    when {
                        // Wer offen bleibt, hat diese Runde verpasst. Einmaliges hat keine Runden.
                        open && !it.once -> missedRounds(it, today, zone) + 1

                        state == SubtaskState.CHECKED -> 0

                        else -> it.missed
                    }
                closed.copy(doneAt = null, missed = missed)
            }

            // Nie abgehakt zählt ab `remindFrom`, das gleich weiterrückt.
            open && it.doneAt == null -> {
                closed.copy(dueSince = it.dueSince ?: firstDue(it, zone))
            }

            else -> {
                closed
            }
        }
    }

/** Ab wann ein nie abgehakter Unterpunkt dran ist. */
internal fun Task.firstDue(
    subtask: Subtask,
    zone: ZoneId,
): LocalDate = maxOf(remindFrom.date, subtask.addedAt?.atZone(zone)?.toLocalDate() ?: remindFrom.date)
