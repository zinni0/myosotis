package io.github.zinni0.myosotis.app

import android.content.Context
import io.github.zinni0.myosotis.app.reminders.AndroidAlarms
import io.github.zinni0.myosotis.app.reminders.AndroidNotifications
import io.github.zinni0.myosotis.app.reminders.PreferencesReminderMemory
import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.TaskStore
import java.time.ZoneId

fun Context.taskRepository() = TaskRepository(TaskStore(filesDir.toPath().resolve("tasks.json")))

fun Context.weeksSetting(): WeeksSetting {
    val preferences = getSharedPreferences("settings", Context.MODE_PRIVATE)
    return object : WeeksSetting {
        override var weeks: Int?
            get() = preferences.getInt("weeks", 0).takeIf { it > 0 }
            set(value) = preferences.edit().putInt("weeks", value ?: 0).apply()
    }
}

fun Context.digestSetting(): DigestSetting {
    val preferences = getSharedPreferences("settings", Context.MODE_PRIVATE)
    return object : DigestSetting {
        override var times: DigestTimes
            get() = digestTimesOf(preferences.getString("morning", null), preferences.getString("evening", null))
            set(value) =
                preferences
                    .edit()
                    .putString("morning", value.morning.toString())
                    .putString("evening", value.evening.toString())
                    .apply()
    }
}

fun Context.reminderScheduling() =
    ReminderScheduling(
        taskRepository(),
        AndroidAlarms(this),
        AndroidNotifications(this),
        PreferencesReminderMemory(this),
        ZoneId::systemDefault,
        digestSetting()::times,
    )
