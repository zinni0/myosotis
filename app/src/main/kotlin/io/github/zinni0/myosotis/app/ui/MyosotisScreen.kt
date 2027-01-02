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
        val actions =
            ListActions(
                add = model::add,
                edit = model::edit,
                done = model::complete,
                skip = model::skipToday,
                reopen = model::reopen,
                undoSkip = model::undoSkip,
                undo = model::undo,
                undoShown = model::dismissUndo,
                checkSubtask = model::checkSubtask,
                uncheckSubtask = model::uncheckSubtask,
                addSubtask = model::addSubtask,
                weeks = model::selectWeeks,
                digestTimes = model::selectDigestTimes,
                sync =
                    SyncActions(
                        load = model::loadSync,
                        enter = { model.enterCredentials() },
                        cancel = { model.cancelCredentials() },
                        setUp = { token, password, repeated -> model.setUpSync(token, password, repeated) },
                        remove = { model.removeSync() },
                        now = model::syncNow,
                        resetState = model::resetSyncState,
                    ),
            )
        TaskListScreen(state, actions, hints)
    } else {
        BackHandler(onBack = model::close)
        EditorScreen(
            editor = editor,
            state = state,
            actions = EditorActions(model::change, model::save, model::close, model::delete),
        )
    }
}
