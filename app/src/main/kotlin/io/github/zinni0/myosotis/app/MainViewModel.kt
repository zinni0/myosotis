package io.github.zinni0.myosotis.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import java.time.Instant
import java.time.ZoneId

/** Hält den [AppModel] über Drehen und Größenänderungen hinweg. */
class MainViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    val model =
        AppModel(
            application.taskRepository(),
            Instant::now,
            ZoneId::systemDefault,
            application.reminderScheduling(),
            application.weeksSetting(),
            savedState.editorMemory(),
        )
}

private fun SavedStateHandle.editorMemory(): EditorMemory {
    val handle = this
    return object : EditorMemory {
        override var editor: Editor?
            get() = handle.get<HashMap<String, String>>("editor")?.let(::restoreEditor)
            set(value) {
                handle["editor"] = value?.toSaved()
            }
    }
}
