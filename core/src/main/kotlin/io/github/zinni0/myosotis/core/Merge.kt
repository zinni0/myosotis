package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Führt zwei Stände mit ihrem gemeinsamen Vorfahren [base] zusammen, zugeordnet über die id.
 * Das Ergebnis hängt nicht davon ab, welcher Stand [local] ist, so kommen beide Geräte zum selben.
 */
fun merge(
    base: List<Task>,
    local: List<Task>,
    remote: List<Task>,
    zone: ZoneId,
): List<Task> {
    listOf(base, local, remote).forEach(::requireUniqueIds)
    val before = base.associateBy { it.id }
    val mine = local.associateBy { it.id }
    val theirs = remote.associateBy { it.id }
    val (first, second) =
        listOf(local, remote).map { tasks -> tasks.map { it.id } }.sortedByDescending { it.toString() }
    // Eine fehlende Aufgabe ist nicht gelöscht, dafür gibt es `deletedAt`.
    val ids = (mergeOrder(base.map { it.id }, first, second) + base.map { it.id }).distinct()
    return ids.map { mergePresent(before[it], mine[it], theirs[it], zone) }
}

private fun requireUniqueIds(tasks: List<Task>) {
    requireUnique(tasks.map { it.id }, "Aufgaben")
    tasks.forEach { task -> requireUnique(task.subtasks.map { it.id }, "Unterpunkt") }
}

private fun requireUnique(
    ids: List<String>,
    kind: String,
) = require(ids.size == ids.toSet().size) { "Doppelte $kind-id: $ids" }

private fun mergePresent(
    base: Task?,
    local: Task?,
    remote: Task?,
    zone: ZoneId,
): Task {
    if (local != null && remote != null) return mergeTask(base, local, remote, zone)
    return local ?: remote ?: checkNotNull(base)
}

/** Beide Stände samt Vorfahren, [preferred] gewinnt, wenn beide dasselbe geändert haben. */
private class Sides<T>(
    val base: T?,
    val preferred: T,
    val other: T,
) {
    fun <V> pick(field: (T) -> V): V {
        val value = field(preferred)
        return if (base != null && field(base) == value) field(other) else value
    }
}

/** Wurde ein Unterpunkt nur auf einer Seite entfernt, bleibt es, wenn die andere es bearbeitet hat. */
private fun <T : Any> mergeEntry(
    base: T?,
    first: T?,
    second: T?,
    edited: (T, T) -> Boolean,
    both: (T?, T, T) -> T,
): T? {
    if (first != null && second != null) return both(base, first, second)
    return (first ?: second)?.takeIf { base == null || edited(base, it) }
}

/**
 * Die Reihenfolge der Seite, die umsortiert hat, sonst die von [preferred]. Neues der anderen folgt,
 * was nur sie noch aus [base] hat, bleibt hinter seinem Vorgänger.
 */
private fun mergeOrder(
    base: List<String>,
    preferred: List<String>,
    other: List<String>,
): List<String> {
    val onlyOtherSorted = isReordered(base, other) && !isReordered(base, preferred)
    val (leading, following) =
        if (onlyOtherSorted || preferred == base) other to preferred else preferred to other
    val result = leading.toMutableList()
    following.forEachIndexed { index, id ->
        if (id in result) return@forEachIndexed
        val position = if (id in base) result.indexOf(following.getOrNull(index - 1)) + 1 else result.size
        result.add(position, id)
    }
    return result
}

/** Nur die gemeinsamen zählen, Hinzufügen und Entfernen sortiert nicht um. */
private fun isReordered(
    base: List<String>,
    side: List<String>,
): Boolean = side.filter { it in base } != base.filter { it in side }

private fun mergeTask(
    base: Task?,
    local: Task,
    remote: Task,
    zone: ZoneId,
): Task =
    when {
        local == remote -> local
        local == base -> remote
        remote == base -> local
        else -> combine(base, local, remote, zone)
    }

/** Beide haben die Aufgabe geändert. Ein gemerkter Stand für "Rückgängig" passt dann nicht mehr. */
private fun combine(
    base: Task?,
    local: Task,
    remote: Task,
    zone: ZoneId,
): Task {
    val newer = compareByDescending<Task> { it.updatedAt }.thenByDescending { it.toString() }
    val (preferred, other) = listOf(local, remote).sortedWith(newer)
    val sides = Sides(base, preferred, other)
    // Eine Erledigung geht nicht verloren.
    // Die weiter fortgeschrittene Runde zählt, bei derselben die spätere Erledigung.
    val furthest = compareByDescending<Task> { it.remindFrom.date }.thenByDescending { it.doneAt }
    val done = listOf(preferred, other).filter { it.isCompletedSince(base) }.sortedWith(furthest)
    val completed = done.firstOrNull()
    val round = roundEnd(done)
    val subtasks = mergeSubtasks(sides, round)
    val merged =
        preferred.copy(
            title = sides.pick { it.title },
            notes = sides.pick { it.notes },
            priority = sides.pick { it.priority },
            days = sides.pick { it.days },
            postponements = mergePostponements(sides),
            subtasks = subtasks,
            missed = mergeMissed(sides, round, subtasks),
            deletedAt = mergeDeletion(sides),
            undo = null,
        )
    val result = merged.with(completed?.schedule() ?: sides.pick { it.schedule() })
    return if (completed == null) result.completingRound(sides, zone) else result
}

/** [closer] hat die Runde abgeschlossen, [peer] dieselbe auch, nur früher. */
private class RoundEnd(
    val closer: Task,
    val peer: Task?,
) {
    /** Der Abschluss leert die Haken, was [peer] noch hat, gehört schon zur neuen Runde. */
    fun laterCheck(subtaskId: String): Subtask? = peer?.subtasks?.find { it.id == subtaskId && it.doneAt != null }

    /** Bei demselben Zeitpunkt ist es derselbe Abschluss, etwa schon zusammengeführt. Dann zählt alles. */
    fun isLater(entry: MissedRounds): Boolean {
        val since = peer?.doneAt ?: return false
        return since == closer.doneAt || entry.at > since
    }

    /** Ob [closer] diese Runden nach seinem Abschluss selbst festgehalten hat. */
    fun closerHasLater(subtaskId: String?): Boolean =
        closer.missed.any { it.subtaskId == subtaskId && it.at > checkNotNull(closer.doneAt) }
}

/** [done] sind die Seiten, die erledigt haben, die maßgebliche zuerst. */
private fun roundEnd(done: List<Task>): RoundEnd? {
    val closer = done.firstOrNull()?.takeIf { it.repeat != null } ?: return null
    val peer = done.getOrNull(1)?.takeIf { it.remindFrom == closer.remindFrom && it.deadline == closer.deadline }
    return RoundEnd(closer, peer)
}

/** Haben beide Seiten abgehakt und ist damit nichts mehr dran, ist die Runde erledigt. */
private fun Task.completingRound(
    sides: Sides<Task>,
    zone: ZoneId,
): Task {
    val base = sides.base ?: return this
    val both = listOf(sides.preferred, sides.other)
    val at = both.flatMap { it.checksSince(base) }.maxOrNull() ?: updatedAt
    val today = at.atZone(zone).toLocalDate()
    val due = base.subtasks.filter { base.stateOf(it, today, zone) == SubtaskState.DUE }
    // Jede Seite muss einen eigenen Haken beitragen, ein schon übernommener zählt nicht doppelt.
    val (mine, theirs) = both.map { it.checkedOf(due) }
    if (!isOpen || (mine - theirs).isEmpty() || (theirs - mine).isEmpty() || !isRoundDone(today, zone)) return this
    // Kein Stand für "Rückgängig", beide Seiten haben die Aufgabe geändert.
    return complete(at, zone).copy(updatedAt = updatedAt, undo = null).keepingClearedChecks(subtasks)
}

/** Wie in [inRoundOf], sonst ginge eine gerettete Bearbeitung beim nächsten Mal verloren. */
private fun Task.keepingClearedChecks(before: List<Subtask>): Task {
    val checked = before.filter { it.rhythm == null }.associate { it.id to it.doneAt }
    return copy(subtasks = subtasks.map { it.copy(previousDoneAt = checked[it.id] ?: it.previousDoneAt) })
}

private fun Task.checksSince(base: Task): List<Instant> {
    val before = base.subtasks.associateBy { it.id }
    return subtasks.filter { it.isCheckedSince(before[it.id]) }.mapNotNull { it.doneAt }
}

/**
 * Einmalige verschwinden beim Abhaken. Nur dann steht er noch im gemerkten Stand,
 * Entfernen im Editor verwirft den.
 */
private fun Task.checkedOf(due: List<Subtask>): Set<String> =
    due
        .filter { before ->
            val now = subtasks.find { it.id == before.id }
            now?.isCheckedSince(before) ?: (before.once && remembers(before.id))
        }.map { it.id }
        .toSet()

private fun Task.remembers(subtaskId: String): Boolean =
    generateSequence(undo) { it.undo }.any { state -> state.subtasks.any { it.id == subtaskId } }

/** Der Terminstand gehört zusammen, sonst entstünden Mischzustände. */
private data class Schedule(
    val remindFrom: DueDate,
    val deadline: DueDate?,
    val repeat: Repeat?,
    val notBefore: LocalDate?,
    val doneAt: Instant?,
)

private fun Task.schedule() = Schedule(remindFrom, deadline, repeat, notBefore, doneAt)

private fun Task.with(schedule: Schedule) =
    copy(
        remindFrom = schedule.remindFrom,
        deadline = schedule.deadline,
        repeat = schedule.repeat,
        notBefore = schedule.notBefore,
        doneAt = schedule.doneAt,
    )

/** Die Bearbeitung gewinnt gegen das Löschen. */
private fun mergeDeletion(sides: Sides<Task>): Instant? {
    val deletedAt = sides.pick { it.deletedAt } ?: return null
    val base = sides.base?.content()
    val editedAlive =
        listOf(sides.preferred, sides.other).any { it.deletedAt == null && it.content() != base }
    return deletedAt.takeUnless { editedAlive }
}

private fun Task.content() = copy(deletedAt = null, updatedAt = Instant.EPOCH, undo = null)

/** Derselbe Aufschub auf beiden Geräten zählt einmal. */
private fun mergePostponements(sides: Sides<Task>): List<Postponement> =
    mergeHistory(sides, sides.preferred, { it.postponements }, { it.at }) { own, theirs ->
        val known = own.map { Triple(it.field, it.from, it.to) }.toSet()
        theirs.filterNot { Triple(it.field, it.from, it.to) in known }
    }

/**
 * Der erste neue Eintrag je Unterpunkt zählt auf beiden Seiten ab demselben Stand.
 * Haben beide einen, sind es dieselben ausgefallenen Runden.
 *
 * Nach einem Abschluss gilt der Verlauf seiner Seite. Von der anderen bleiben Unterpunkte mit
 * eigenem Rhythmus und was sie danach abgehakt hat, die übrigen Runden sind schon gezählt.
 */
private fun mergeMissed(
    sides: Sides<Task>,
    round: RoundEnd?,
    subtasks: List<Subtask>,
): List<MissedRounds> {
    val ownRhythm = subtasks.filter { it.rhythm != null }.map { it.id }.toSet()
    return mergeHistory(sides, round?.closer ?: sides.preferred, { it.missed }, { it.at }) { own, theirs ->
        val counted = own.map { it.subtaskId }.toSet()
        val (later, earlier) = theirs.partition { round?.isLater(it) == true }
        val repeated = earlier.distinctBy { it.subtaskId }.filter { it.subtaskId in counted }
        val independent = earlier.filter { round == null || it.subtaskId in ownRhythm }
        independent - repeated.toSet() + later.filterNot { round?.closerHasLater(it.subtaskId) == true }
    }
}

/** Vereinigung beider Verläufe. Was eine Seite entfernt hat, etwa durch "Rückgängig", bleibt weg. */
private fun <T> mergeHistory(
    sides: Sides<Task>,
    leading: Task,
    history: (Task) -> List<T>,
    at: (T) -> Instant,
    withoutRepeated: (own: List<T>, theirs: List<T>) -> List<T>,
): List<T> {
    val base = sides.base?.let(history).orEmpty()
    val own = history(leading)
    val theirs = history(if (leading === sides.preferred) sides.other else sides.preferred)
    val kept = base.filter { it in own && it in theirs }
    val added = own - base.toSet()
    return (kept + added + withoutRepeated(added, theirs - base.toSet())).distinct().sortedBy(at)
}

private fun mergeSubtasks(
    sides: Sides<Task>,
    round: RoundEnd?,
): List<Subtask> {
    val base =
        sides.base
            ?.subtasks
            .orEmpty()
            .associateBy { it.id }
    val preferred = sides.preferred.subtasks.associateBy { it.id }
    val other = sides.other.subtasks.associateBy { it.id }
    val closed =
        round
            ?.closer
            ?.subtasks
            .orEmpty()
            .associateBy { it.id }
    return mergeOrder(base.keys.toList(), preferred.keys.toList(), other.keys.toList()).mapNotNull { id ->
        val side = if (id in preferred) sides.preferred else sides.other
        val closedRound = side.repeat != null && side.isCompletedSince(sides.base)
        mergeEntry(
            base[id],
            preferred[id],
            other[id],
            { old, new -> isEdited(old, new, closedRound) },
            { old, first, second -> mergeSubtask(old, first, second, closed[id]) },
        )?.let { if (round == null) it else it.inRoundOf(round, base[id]) }
    }
}

/** Ohne eigenen Rhythmus gilt der Haken der Seite, die die Runde abgeschlossen hat, oder ein späterer. */
private fun Subtask.inRoundOf(
    round: RoundEnd,
    base: Subtask?,
): Subtask {
    if (rhythm != null) return this
    val closed = round.closer.subtasks.find { it.id == id }
    val source =
        listOfNotNull(round.laterCheck(id), closed)
            .filter { it.hasKindOf(this) }
            .maxByOrNull { it.doneAt ?: Instant.MIN }
    // Der geleerte Haken bleibt als früherer, sonst wäre die Bearbeitung nicht mehr zu erkennen.
    return source?.let { with(it.check()) }
        ?: copy(doneAt = null, previousDoneAt = doneAt ?: base?.doneAt ?: previousDoneAt)
}

/** Was beim Abschluss einer Runde von selbst passiert, ist keine Bearbeitung. */
private fun isEdited(
    base: Subtask,
    subtask: Subtask,
    closedRound: Boolean,
): Boolean {
    val cleared = closedRound && base.rhythm == null && subtask.doneAt == null
    // Beim Abhaken wird der frühere Haken auch geleert, nur ein neu gemerkter zählt.
    val remembered = subtask.previousDoneAt != null && subtask.previousDoneAt != base.previousDoneAt
    return subtask.title != base.title ||
        subtask.rhythm != base.rhythm ||
        subtask.once != base.once ||
        subtask.early != base.early ||
        remembered ||
        // Auch ein zurückgenommener Haken zählt, der beim Rundenabschluss geleerte nicht.
        (subtask.doneAt != base.doneAt && !cleared)
}

private fun Task.isCompletedSince(base: Task?): Boolean {
    val done = doneAt ?: return false
    val before = base?.doneAt ?: return true
    return done > before
}

private fun Subtask.isCheckedSince(base: Subtask?): Boolean {
    val done = doneAt ?: return false
    val before = base?.doneAt ?: return true
    return done > before
}

private fun mergeSubtask(
    base: Subtask?,
    preferred: Subtask,
    other: Subtask,
    closed: Subtask?,
): Subtask {
    val sides = Sides(base, preferred, other)
    // Zusammen gewählt, sonst gäbe es einen einmaligen mit Rhythmus.
    val kind = sides.pick { it.rhythm to it.once }
    val merged =
        preferred.copy(
            title = sides.pick { it.title },
            rhythm = kind.first,
            once = kind.second,
            early = sides.pick { it.early },
            addedAt = sides.pick { it.addedAt },
        )
    // Für die Buchführung zum Rundenabschluss führt dessen Seite.
    val leading = if (closed == other) Sides(base, other, preferred) else sides
    return merged.with(mergeCheck(leading, merged))
}

/** Bei eigenem Rhythmus überdauert ein Haken die Runde, er geht auch gegen einen neueren Abschluss nicht verloren. */
private fun mergeCheck(
    sides: Sides<Subtask>,
    merged: Subtask,
): Check {
    // Nach einem Wechsel der Art gilt der Haken der alten nicht mehr.
    val sameKind = listOf(sides.preferred, sides.other).filter { it.hasKindOf(merged) }
    if (sameKind.size == 1) return sameKind.single().check()
    val checked = sameKind.filter { it.isCheckedSince(sides.base) }
    return if (merged.rhythm != null && checked.size == 1) checked.single().check() else sides.pick { it.check() }
}

private fun Subtask.hasKindOf(other: Subtask) = (rhythm == null) == (other.rhythm == null) && once == other.once

/** Die Felder rund um den Haken gehören zusammen. */
private data class Check(
    val doneAt: Instant?,
    val previousDoneAt: Instant?,
    val carried: Boolean,
    val missed: Int,
    val dueSince: LocalDate?,
)

private fun Subtask.check() = Check(doneAt, previousDoneAt, carried, missed, dueSince)

private fun Subtask.with(check: Check) =
    copy(
        doneAt = check.doneAt,
        previousDoneAt = check.previousDoneAt,
        carried = check.carried,
        missed = check.missed,
        dueSince = check.dueSince,
    )
