package io.github.zinni0.myosotis.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import java.time.Instant
import java.time.ZoneId

/** Hält den [AppModel] über Drehen und Größenänderungen hinweg. */
class MainViewModel(
    application: Application,
) : AndroidViewModel(application) {
    val model =
        AppModel(
            application.taskRepository(),
            Instant::now,
            ZoneId::systemDefault,
            application.reminderScheduling(),
            application.weeksSetting(),
        )
}
