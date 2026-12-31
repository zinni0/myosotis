package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.complete
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** So kurz nach einer Erledigung gilt ein weiteres Antippen als versehentlich. */
private val DOUBLE_TAP = Duration.ofSeconds(5)

/** Gelöschtes bleibt als Markierung in der Datei, wird aber nicht angezeigt. */
fun List<Task>.visible(): List<Task> =
    filter { it.deletedAt == null }
        .sortedWith(compareBy<Task> { it.isDone }.thenBy { it.dueSortKey() })

private fun Task.dueSortKey() = (deadline ?: remindFrom).let { it.date.atTime(it.time ?: LocalTime.MAX) }

fun List<Task>.complete(
    id: String,
    at: Instant,
    zone: ZoneId,
): List<Task> = change(id) { if (it.wasJustCompleted(at)) it else it.complete(at, zone) }

/** `complete` ist bei Wiederholungen nicht idempotent. */
private fun Task.wasJustCompleted(at: Instant): Boolean =
    doneAt != null && Duration.between(doneAt, at).abs() < DOUBLE_TAP

fun List<Task>.delete(
    id: String,
    at: Instant,
): List<Task> = change(id) { it.copy(deletedAt = at, updatedAt = at) }

/** [id] ist `null` bei einer neuen Aufgabe. */
fun List<Task>.save(
    id: String?,
    draft: TaskDraft,
    at: Instant,
): List<Task> = if (id == null) this + draft.createTask(at) else change(id) { it.edit(draft, at) }

private fun List<Task>.change(
    id: String,
    change: (Task) -> Task,
): List<Task> = map { if (it.id == id) change(it) else it }
