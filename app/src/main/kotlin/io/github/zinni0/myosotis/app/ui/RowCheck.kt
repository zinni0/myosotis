package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import io.github.zinni0.myosotis.app.SubtaskLine
import io.github.zinni0.myosotis.core.SubtaskState
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.canReopen

/** Was ein Tipp auf eine Zeile tut: abhaken oder den Haken zurücknehmen. */
class RowCheck(
    val checked: Boolean,
    val enabled: Boolean,
    val toggle: () -> Unit,
)

/** [checked] zeigt eine erledigte Runde. */
fun taskCheck(
    task: Task,
    checked: Boolean,
    actions: ListActions,
) = RowCheck(checked, enabled = !checked || task.canReopen) {
    if (checked) actions.reopen(task) else actions.done(task.id)
}

fun subtaskCheck(
    taskId: String,
    line: SubtaskLine,
    actions: ListActions,
): RowCheck {
    val checked = line.state == SubtaskState.CHECKED
    return RowCheck(checked, enabled = checked || line.canCheck) {
        if (checked) {
            actions.uncheckSubtask(taskId, line.subtask.id)
        } else {
            actions.checkSubtask(taskId, line.subtask.id)
        }
    }
}

/** Die ganze Zeile ist für TalkBack ein Kontrollkästchen, [label] nennt nur, was ein Tipp tut. */
fun Modifier.checks(
    check: RowCheck,
    label: String,
): Modifier =
    toggleable(value = check.checked, enabled = check.enabled, role = Role.Checkbox) { check.toggle() }
        .semantics { onClick(label = label, action = null) }
