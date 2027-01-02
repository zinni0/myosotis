package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

private const val ORIGINAL = "original."

/** Bewahrt den offenen Editor über das Ende des Prozesses hinaus. */
interface EditorMemory {
    var editor: Editor?
}

/** Als einfache Texte, damit Android sie mit dem Zustand der Activity speichern kann. */
fun Editor.toSaved(): HashMap<String, String> {
    val values = listOf("id" to id, "showErrors" to showErrors.toString())
    val all = values + draft.toSaved("") + original?.toSaved(ORIGINAL).orEmpty()
    return HashMap(all.mapNotNull { (key, value) -> value?.let { key to it } }.toMap())
}

private fun TaskDraft.toSaved(prefix: String): List<Pair<String, String?>> {
    val values =
        listOf(
            "subtasks" to subtasks.size.toString(),
            "title" to title,
            "notes" to notes,
            "priority" to priority.name,
            "days" to days.joinToString(",") { it.name },
            "remindDate" to remindFrom.date.toString(),
            "remindTime" to remindFrom.time?.toString(),
            "deadlineDate" to deadline?.date?.toString(),
            "deadlineTime" to deadline?.time?.toString(),
            "interval" to repeat?.interval,
            "unit" to repeat?.unit?.name,
            "basis" to repeat?.basis?.name,
            "doneAt" to doneAt?.toString(),
        )
    val all = values + subtasks.flatMapIndexed { index, subtask -> subtask.toSaved("sub$index.") }
    return all.map { (key, value) -> prefix + key to value }
}

private fun SubtaskDraft.toSaved(prefix: String): List<Pair<String, String?>> =
    listOf(
        "${prefix}id" to id,
        "${prefix}title" to title,
        "${prefix}kind" to kind.name,
        "${prefix}interval" to interval,
        "${prefix}unit" to unit.name,
        "${prefix}early" to early.toString(),
    )

private fun Map<String, String>.subtask(prefix: String) =
    SubtaskDraft(
        id = getValue("${prefix}id"),
        title = getValue("${prefix}title"),
        kind = SubtaskKind.valueOf(getValue("${prefix}kind")),
        interval = getValue("${prefix}interval"),
        unit = RepeatUnit.valueOf(getValue("${prefix}unit")),
        early = getValue("${prefix}early").toBoolean(),
    )

/** Gegenstück zu [toSaved], `null` bei allem, was nicht von dort stammt. */
fun restoreEditor(saved: Any?): Editor? {
    val entries = (saved as? Map<*, *>)?.entries ?: return null
    if (entries.any { it.key !is String || it.value !is String }) return null
    return try {
        parseEditor(entries.associate { it.key as String to it.value as String })
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: NoSuchElementException) {
        null
    } catch (_: DateTimeException) {
        null
    }
}

private fun parseEditor(saved: Map<String, String>): Editor {
    val original =
        saved
            .filterKeys { it.startsWith(ORIGINAL) }
            .mapKeys { it.key.removePrefix(ORIGINAL) }
            .takeIf { it.isNotEmpty() }
    return Editor(saved["id"], parseDraft(saved), saved.getValue("showErrors").toBoolean(), original?.let(::parseDraft))
}

private fun parseDraft(saved: Map<String, String>) =
    TaskDraft(
        remindFrom = requireNotNull(saved.due("remind")),
        title = saved.getValue("title"),
        notes = saved.getValue("notes"),
        priority = Priority.valueOf(saved.getValue("priority")),
        days = saved.days(),
        deadline = saved.due("deadline"),
        repeat = saved.repeat(),
        subtasks = List(saved.getValue("subtasks").toInt()) { saved.subtask("sub$it.") },
        doneAt = saved["doneAt"]?.let(Instant::parse),
    )

private fun Map<String, String>.days(): Set<DayOfWeek> =
    getValue("days")
        .split(",")
        .filter { it.isNotEmpty() }
        .map(DayOfWeek::valueOf)
        .toSet()

private fun Map<String, String>.due(prefix: String): DueDate? {
    val date = get("${prefix}Date") ?: return null
    return DueDate(LocalDate.parse(date), get("${prefix}Time")?.let(LocalTime::parse))
}

private fun Map<String, String>.repeat(): RepeatDraft? {
    val interval = get("interval") ?: return null
    return RepeatDraft(interval, RepeatUnit.valueOf(getValue("unit")), RepeatBasis.valueOf(getValue("basis")))
}
