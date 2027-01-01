package io.github.zinni0.myosotis.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import io.github.zinni0.myosotis.app.AppModel
import io.github.zinni0.myosotis.app.UiState

@Composable
fun MyosotisScreen(
    state: UiState,
    model: AppModel,
    hints: @Composable () -> Unit,
) {
    val editor = state.editor
    if (editor == null) {
        TaskListScreen(
            state = state,
            onAdd = model::add,
            onEdit = model::edit,
            onDone = model::complete,
            onWeeks = model::selectWeeks,
            onDigestTimes = model::selectDigestTimes,
            hints = hints,
        )
    } else {
        BackHandler(onBack = model::close)
        EditorScreen(
            editor = editor,
            state = state,
            actions = EditorActions(model::change, model::save, model::close, model::delete),
        )
    }
}
