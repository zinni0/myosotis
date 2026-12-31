package io.github.zinni0.myosotis.app.reminders

import android.content.Context
import java.time.Instant

/** Was je Aufgabe geplant und gezeigt wurde, um Verpasstes nachzuholen. */
data class ReminderState(
    /** Zeitpunkt des zuletzt gestellten Alarms. */
    val next: Instant? = null,
    /** Der Alarm holt eine verpasste Erinnerung nach und wartet auf das Ende der Ruhezeit. */
    val catchUp: Boolean = false,
    /** Eine Erinnerung wurde gezeigt, seit die Aufgabe zuletzt geändert wurde. */
    val shown: Boolean = false,
) {
    fun encode(): String = "${next?.toEpochMilli() ?: ""},$catchUp,$shown"

    companion object {
        fun decode(text: String?): ReminderState {
            val parts = text?.split(",")?.takeIf { it.size == 3 } ?: return ReminderState()
            val next = parts[0].toLongOrNull()?.let(Instant::ofEpochMilli)
            return ReminderState(next, parts[1].toBoolean(), parts[2].toBoolean())
        }
    }
}

interface ReminderMemory {
    operator fun get(taskId: String): ReminderState

    operator fun set(
        taskId: String,
        state: ReminderState,
    )

    fun forget(taskId: String)
}

class PreferencesReminderMemory(
    context: Context,
) : ReminderMemory {
    private val preferences = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    override fun get(taskId: String) = ReminderState.decode(preferences.getString(taskId, null))

    override fun set(
        taskId: String,
        state: ReminderState,
    ) = preferences.edit().putString(taskId, state.encode()).apply()

    override fun forget(taskId: String) = preferences.edit().remove(taskId).apply()
}
