package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Bewahrt den offenen Editor über das Ende des Prozesses hinaus. */
interface EditorMemory {
    var editor: Editor?
}

/** Als einfache Texte, damit Android sie mit dem Zustand der Activity speichern kann. */
fun Editor.toSaved(): HashMap<String, String> {
    val values =
        listOf(
            "id" to id,
            "subtasks" to draft.subtasks.size.toString(),
            "showErrors" to showErrors.toString(),
            "title" to draft.title,
            "notes" to draft.notes,
            "priority" to draft.priority.name,
            "days" to draft.days.joinToString(",") { it.name },
            "remindDate" to draft.remindFrom.date.toString(),
            "remindTime" to draft.remindFrom.time?.toString(),
            "deadlineDate" to draft.deadline?.date?.toString(),
            "deadlineTime" to draft.deadline?.time?.toString(),
            "interval" to draft.repeat?.interval,
            "unit" to draft.repeat?.unit?.name,
            "basis" to draft.repeat?.basis?.name,
        )
    val all = values + draft.subtasks.flatMapIndexed { index, subtask -> subtask.toSaved("sub$index.") }
    return HashMap(all.mapNotNull { (key, value) -> value?.let { key to it } }.toMap())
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
    val draft =
        TaskDraft(
            remindFrom = requireNotNull(saved.due("remind")),
            title = saved.getValue("title"),
            notes = saved.getValue("notes"),
            priority = Priority.valueOf(saved.getValue("priority")),
            days = saved.days(),
            deadline = saved.due("deadline"),
            repeat = saved.repeat(),
            subtasks = List(saved.getValue("subtasks").toInt()) { saved.subtask("sub$it.") },
        )
    return Editor(saved["id"], draft, saved.getValue("showErrors").toBoolean())
}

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
