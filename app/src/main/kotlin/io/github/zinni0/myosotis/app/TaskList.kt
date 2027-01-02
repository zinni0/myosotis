package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.addSubtask
import io.github.zinni0.myosotis.core.checkSubtask
import io.github.zinni0.myosotis.core.complete
import io.github.zinni0.myosotis.core.isPossibleOn
import io.github.zinni0.myosotis.core.needOrder
import io.github.zinni0.myosotis.core.reopen
import io.github.zinni0.myosotis.core.skipToday
import io.github.zinni0.myosotis.core.startDate
import io.github.zinni0.myosotis.core.uncheckSubtask
import io.github.zinni0.myosotis.core.undoLast
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** So kurz nach einer Erledigung gilt ein weiteres Antippen als versehentlich. */
private val DOUBLE_TAP = Duration.ofSeconds(5)

/**
 * Zuerst, was heute dran und möglich ist, nach Handlungsbedarf, dann heute Unmögliches,
 * dann Späteres nach Datum, zuletzt Erledigtes.
 * Gelöschtes bleibt als Markierung in der Datei, wird aber nicht angezeigt.
 */
fun List<Task>.visible(today: LocalDate): List<Task> =
    filter { it.deletedAt == null }
        .sortedWith(
            compareBy<Task> { it.group(today) }
                // Zuletzt Erledigtes zuerst.
                .thenByDescending { if (it.isDone) it.doneAt else null }
                .thenBy { if (it.group(today) == Group.LATER) it.startDate else LocalDate.MIN }
                .then(needOrder(today)),
        )

private enum class Group { DUE, NOT_TODAY, LATER, DONE }

private fun Task.group(today: LocalDate) =
    when {
        isDone -> Group.DONE
        startDate > today -> Group.LATER
        !isPossibleOn(today) -> Group.NOT_TODAY
        else -> Group.DUE
    }

fun List<Task>.complete(
    id: String,
    at: Instant,
    zone: ZoneId,
): List<Task> = change(id) { if (it.wasJustCompleted(at)) it else it.complete(at, zone) }

/** Ein zweites Antippen, nachdem der Haken die Runde erledigt hat, hakt nicht schon die nächste ab. */
fun List<Task>.checkSubtask(
    id: String,
    subtaskId: String,
    at: Instant,
    zone: ZoneId,
): List<Task> = change(id) { if (it.wasJustCompleted(at)) it else it.checkSubtask(subtaskId, at, zone) }

fun List<Task>.uncheckSubtask(
    id: String,
    subtaskId: String,
    at: Instant,
): List<Task> = change(id) { it.uncheckSubtask(subtaskId, at) }

fun List<Task>.addSubtask(
    id: String,
    title: String,
    at: Instant,
): List<Task> = change(id) { it.addSubtask(title, at) }

/** `complete` ist bei Wiederholungen nicht idempotent. */
private fun Task.wasJustCompleted(at: Instant): Boolean =
    doneAt != null && Duration.between(doneAt, at).abs() < DOUBLE_TAP

fun List<Task>.skipToday(
    id: String,
    at: Instant,
    today: LocalDate,
): List<Task> = change(id) { it.skipToday(at, today) }

/** Nur solange seit der Aktion nichts geschah, [updatedAt] ist ihr Zeitstempel. */
fun List<Task>.undo(
    id: String,
    updatedAt: Instant,
    at: Instant,
): List<Task> = change(id) { if (it.updatedAt == updatedAt) it.undoLast(at) else it }

/** Nur, wenn noch die angezeigte Erledigung [doneAt] gilt. */
fun List<Task>.reopen(
    id: String,
    doneAt: Instant?,
    at: Instant,
): List<Task> = change(id) { if (it.doneAt == doneAt) it.reopen(at) else it }

fun List<Task>.delete(
    id: String,
    at: Instant,
): List<Task> = change(id) { it.copy(deletedAt = at, updatedAt = at) }

/** [id] ist `null` bei einer neuen Aufgabe, [original] der Stand beim Öffnen des Editors. */
fun List<Task>.save(
    id: String?,
    draft: TaskDraft,
    at: Instant,
    original: TaskDraft? = null,
): List<Task> = if (id == null) this + draft.createTask(at) else change(id) { it.editedSince(original, draft, at) }

/** Wurde die Aufgabe inzwischen gelöscht, holt eine Änderung sie zurück, unverändert bleibt sie gelöscht. */
private fun Task.editedSince(
    original: TaskDraft?,
    draft: TaskDraft,
    at: Instant,
): Task {
    if (original == null) return edit(draft, at)
    val revive = deletedAt != null && draft != original
    val current = if (revive) copy(deletedAt = null, updatedAt = at) else this
    return current.edit(draft.changesOnto(original, current.toDraft()), at)
}

private fun List<Task>.change(
    id: String,
    change: (Task) -> Task,
): List<Task> = map { if (it.id == id) change(it) else it }
