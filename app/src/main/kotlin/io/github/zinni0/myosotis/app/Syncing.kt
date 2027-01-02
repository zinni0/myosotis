package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.LocalTasks
import io.github.zinni0.myosotis.core.RemoteStore
import io.github.zinni0.myosotis.core.Sync
import io.github.zinni0.myosotis.core.SyncException
import io.github.zinni0.myosotis.core.SyncFailure
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.TaskStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import kotlin.io.path.listDirectoryEntries

/** So beginnen die Dateien mit dem letzten gemeinsamen Stand. */
private const val BASE_PREFIX = "sync-base-"

/** Wie der letzte Abgleich ausging. */
data class SyncRecord(
    val lastSuccess: Instant? = null,
    val failure: SyncFailure? = null,
)

/** Merkt sich den [SyncRecord] über das Beenden der App hinaus. */
interface SyncMemory {
    var record: SyncRecord
}

/** [revision] zählt, wie oft ein Abgleich lokale Aufgaben geändert hat. */
data class SyncReport(
    val record: SyncRecord = SyncRecord(),
    val running: Boolean = false,
    val revision: Int = 0,
)

/**
 * Führt den Abgleich aus, für Oberfläche und Hintergrund gemeinsam und nie doppelt.
 * [scope] läuft auf dem Thread der Oberfläche, dort werden auch die Erinnerungen geplant.
 */
class Syncing(
    private val credentials: CredentialStore,
    private val repository: TaskRepository,
    private val directory: Path,
    private val remote: (token: String) -> RemoteStore,
    private val memory: SyncMemory,
    private val reminders: ReminderScheduling,
    private val now: () -> Instant,
    private val zone: () -> ZoneId,
    private val scope: CoroutineScope,
    private val background: CoroutineDispatcher,
) {
    private val mutex = Mutex()
    private val mutableReport = MutableStateFlow(SyncReport(memory.record))
    val report: StateFlow<SyncReport> = mutableReport.asStateFlow()

    /** Läuft auch zu Ende, wenn niemand mehr wartet. `null` heißt gelungen oder nicht eingerichtet. */
    fun start(): Deferred<SyncFailure?> = scope.async { mutex.withLock { run() } }

    /** Nach neuen oder entfernten Zugangsdaten gilt das bisherige Ergebnis nicht mehr. */
    fun reset() {
        memory.record = SyncRecord()
        mutableReport.update { it.copy(record = SyncRecord()) }
    }

    private suspend fun run(): SyncFailure? {
        val stored = withContext(background) { credentials.read() }
        val access = (stored as? StoredCredentials.Available)?.credentials ?: return null
        mutableReport.update { it.copy(running = true) }
        val local = RepositoryTasks()
        return try {
            val failure = withContext(background) { sync(access, local) }
            if (withContext(background) { currentId() } == access.id) record(failure)
            failure
        } finally {
            access.password.fill('\u0000')
            // Auch nach einem Fehler kann schon etwas übernommen sein.
            if (local.changed) {
                local.outdated.forEach(reminders::dismiss)
                reminders.replan(now())
            }
            mutableReport.update {
                it.copy(running = false, revision = if (local.changed) it.revision + 1 else it.revision)
            }
        }
    }

    private fun sync(
        access: Credentials,
        local: LocalTasks,
    ): SyncFailure? =
        try {
            // Mit neuen Zugangsdaten beginnt ein neuer Stand, der alte würde nicht mehr passen.
            val base = directory.resolve("$BASE_PREFIX${access.id}.json")
            removeOtherBases(base)
            Sync(remote(access.token), local, TaskStore(base), zone()).run(access.password)
            null
        } catch (e: SyncException) {
            e.failure
        } catch (_: IOException) {
            SyncFailure.LOCAL_SAVE_FAILED
        } catch (_: RuntimeException) {
            // Die Meldung wird nicht gezeigt, sie könnte Inhalte nennen.
            SyncFailure.UNEXPECTED
        }

    private fun removeOtherBases(current: Path) {
        if (!Files.isDirectory(directory)) return
        directory
            .listDirectoryEntries("$BASE_PREFIX*")
            .filter { it.fileName != current.fileName }
            .forEach(Files::deleteIfExists)
    }

    private fun currentId(): String? {
        val stored = credentials.read() as? StoredCredentials.Available ?: return null
        stored.credentials.password.fill('\u0000')
        return stored.credentials.id
    }

    private fun record(failure: SyncFailure?) {
        val success = if (failure == null) now() else memory.record.lastSuccess
        val record = SyncRecord(success, failure)
        memory.record = record
        mutableReport.update { it.copy(record = record) }
    }

    /** Merkt sich, was der Abgleich an den lokalen Aufgaben geändert hat. */
    private inner class RepositoryTasks : LocalTasks {
        var changed = false
        var outdated = emptyList<String>()

        override fun read(): List<Task> = tasks(repository.read())

        override fun update(change: (List<Task>) -> List<Task>) {
            var before = emptyList<Task>()
            val after =
                tasks(
                    repository.update {
                        before = it
                        change(it)
                    },
                )
            if (after == before) return
            changed = true
            val times = after.associate { it.id to it.times() }
            outdated = before.filter { times[it.id] != it.times() }.map { it.id }
        }

        private fun tasks(result: StoreResult): List<Task> =
            when (result) {
                is StoreResult.Success -> result.tasks
                StoreResult.Unreadable -> throw SyncException(SyncFailure.LOCAL_UNREADABLE)
                StoreResult.SaveFailed -> throw SyncException(SyncFailure.LOCAL_SAVE_FAILED)
            }

        /** Ändert sich davon etwas, ist eine gezeigte Erinnerung überholt. */
        private fun Task.times() = listOf(remindFrom, deadline, notBefore, doneAt, deletedAt)
    }
}
