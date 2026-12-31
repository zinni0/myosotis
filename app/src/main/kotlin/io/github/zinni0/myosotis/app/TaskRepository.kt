package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.TaskStore
import java.io.IOException

sealed interface StoreResult {
    data class Success(
        val tasks: List<Task>,
    ) : StoreResult

    /** Die Datei lässt sich nicht lesen und wird deshalb nie überschrieben. */
    data object Unreadable : StoreResult

    data object SaveFailed : StoreResult
}

/** Jeder Zugriff liest neu, damit Oberfläche und Empfänger denselben Stand sehen. */
class TaskRepository(
    private val store: TaskStore,
) {
    fun read(): StoreResult = update { it }

    /** Speichert nur, wenn [change] etwas ändert. */
    fun update(change: (List<Task>) -> List<Task>): StoreResult =
        synchronized(lock) {
            val tasks = load() ?: return StoreResult.Unreadable
            val changed = change(tasks)
            if (changed == tasks || save(changed)) StoreResult.Success(changed) else StoreResult.SaveFailed
        }

    private fun load(): List<Task>? =
        try {
            store.load()
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun save(tasks: List<Task>): Boolean =
        try {
            store.save(tasks)
            true
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            // Ein Wert außerhalb dessen, was sich wieder lesen ließe.
            false
        }

    private companion object {
        val lock = Any()
    }
}
