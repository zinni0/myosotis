package io.github.zinni0.myosotis.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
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
            application.digestSetting(),
            application.credentialStore(),
            application.syncing(),
            application.syncScheduler(),
            viewModelScope,
        )
}

private fun SavedStateHandle.editorMemory(): EditorMemory {
    val handle = this
    return object : EditorMemory {
        override var editor: Editor?
            get() = restoreEditor(handle.get<Any>("editor"))
            set(value) {
                handle["editor"] = value?.toSaved()
            }
    }
}
