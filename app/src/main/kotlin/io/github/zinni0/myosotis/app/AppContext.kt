package io.github.zinni0.myosotis.app

import android.content.Context
import io.github.zinni0.myosotis.app.reminders.AndroidAlarms
import io.github.zinni0.myosotis.app.reminders.AndroidNotifications
import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.TaskStore
import java.time.ZoneId

fun Context.taskRepository() = TaskRepository(TaskStore(filesDir.toPath().resolve("tasks.json")))

fun Context.reminderScheduling() =
    ReminderScheduling(taskRepository(), AndroidAlarms(this), AndroidNotifications(this), ZoneId::systemDefault)
