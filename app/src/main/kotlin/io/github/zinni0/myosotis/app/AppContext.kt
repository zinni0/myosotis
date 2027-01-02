package io.github.zinni0.myosotis.app

import android.content.Context
import io.github.zinni0.myosotis.app.reminders.AndroidAlarms
import io.github.zinni0.myosotis.app.reminders.AndroidNotifications
import io.github.zinni0.myosotis.app.reminders.PreferencesReminderMemory
import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.GitHubStore
import io.github.zinni0.myosotis.core.SyncFailure
import io.github.zinni0.myosotis.core.TaskStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Instant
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

private const val SYNC_PREFERENCES = "sync"

private fun Context.syncMemory(): SyncMemory {
    val preferences = getSharedPreferences(SYNC_PREFERENCES, Context.MODE_PRIVATE)
    return object : SyncMemory {
        override var record: SyncRecord
            get() =
                SyncRecord(
                    preferences.getLong("success", 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli),
                    SyncFailure.entries.find { it.name == preferences.getString("failure", null) },
                )
            set(value) =
                preferences
                    .edit()
                    .putLong("success", value.lastSuccess?.toEpochMilli() ?: 0)
                    .putString("failure", value.failure?.name)
                    .apply()
    }
}

private var sharedSyncing: Syncing? = null
private val syncingLock = Any()

/** Nur einer je Prozess, damit Oberfläche und Hintergrund nie gleichzeitig abgleichen. */
fun Context.syncing(): Syncing =
    synchronized(syncingLock) {
        sharedSyncing ?: applicationContext.newSyncing().also { sharedSyncing = it }
    }

private fun Context.newSyncing() =
    Syncing(
        credentialStore(),
        taskRepository(),
        filesDir.toPath(),
        { GitHubStore(it) },
        syncMemory(),
        reminderScheduling(),
        Instant::now,
        ZoneId::systemDefault,
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        Dispatchers.IO,
    )
