package io.github.zinni0.myosotis.app

import android.content.Context
import io.github.zinni0.myosotis.core.TaskStore

fun Context.taskRepository() = TaskRepository(TaskStore(filesDir.toPath().resolve("tasks.json")))
