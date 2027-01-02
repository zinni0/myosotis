package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.SyncFailure
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.TaskCipher
import io.github.zinni0.myosotis.core.TaskJson
import io.github.zinni0.myosotis.core.TaskStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries

class SyncingTest {
    @TempDir
    lateinit var directory: Path

    private val remote = FakeRemote()
    private val memory = FakeSyncMemory()
    private val alarms = FakeAlarms()
    private val notifications = FakeNotifications()
    private val credentials = CredentialStore(FakeBox(), FakeStorage())
    private val repository by lazy { TaskRepository(TaskStore(directory.resolve("tasks.json"))) }
    private val syncing by lazy {
        val reminders =
            ReminderScheduling(repository, alarms, notifications, FakeMemory(), { ZONE }, { DigestTimes() })
        Syncing(
            credentials,
            repository,
            directory,
            { remote },
            memory,
            reminders,
            { NOW },
            { ZONE },
            CoroutineScope(Dispatchers.Unconfined),
            Dispatchers.Unconfined,
        )
    }

    private fun setUp(token: String = "token") = credentials.save(token, SYNC_PASSWORD, SYNC_PASSWORD)

    private fun sync() = runBlocking { syncing.start().await() }

    private fun upload(vararg tasks: Task) {
        val text = TaskJson.encode(tasks.toList()).toByteArray()
        remote.content = TaskCipher.encrypt(text, SYNC_PASSWORD.toCharArray())
    }

    private fun local() = (repository.read() as StoreResult.Success).tasks

    private fun add(task: Task) = repository.update { it + task }

    private fun bases() = directory.listDirectoryEntries("sync-base-*")

    @Test
    fun `nothing happens without credentials`() {
        assertNull(sync())

        assertEquals(0, remote.reads)
        assertEquals(SyncReport(), syncing.report.value)
    }

    @Test
    fun `tasks arrive, reminders follow and the success is remembered`() {
        setUp()
        upload(task(priority = Priority.MUST))

        assertNull(sync())

        assertEquals(listOf("1"), local().map { it.id })
        assertEquals(setOf("1"), alarms.set.keys)
        assertEquals(SyncReport(SyncRecord(NOW), revision = 1), syncing.report.value)
        assertEquals(SyncRecord(NOW), memory.record)
    }

    @Test
    fun `a task completed elsewhere loses its notification`() {
        setUp()
        add(task())
        sync()
        notifications.shown += "1"
        upload(task().copy(doneAt = NOW, updatedAt = NOW))

        sync()

        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `a failure keeps the time of the last success`() {
        setUp()
        sync()
        remote.failure = SyncFailure.OFFLINE

        assertEquals(SyncFailure.OFFLINE, sync())

        assertEquals(SyncRecord(NOW, SyncFailure.OFFLINE), syncing.report.value.record)
    }

    @Test
    fun `an unreadable task file is not uploaded`() {
        setUp()
        directory.resolve("tasks.json").toFile().writeText("kaputt")

        assertEquals(SyncFailure.LOCAL_UNREADABLE, sync())

        assertNull(remote.content)
    }

    @Test
    fun `new credentials start without the old common state`() {
        setUp()
        add(task())
        sync()
        val old = bases().single()
        // Ein anderes Daten-Repo, in dem dieselbe Aufgabe gelöscht ist.
        upload(task().copy(deletedAt = NOW, updatedAt = NOW))
        setUp("anderes")

        sync()

        assertNull(local().single().deletedAt)
        assertNull(remote.tasks().single().deletedAt)
        assertEquals(1, bases().size)
        assertEquals(false, old in bases())
    }

    @Test
    fun `with the same credentials the deletion arrives`() {
        setUp()
        add(task())
        sync()
        upload(task().copy(deletedAt = NOW, updatedAt = NOW))

        sync()

        assertNotNull(local().single().deletedAt)
    }

    @Test
    fun `an outcome for replaced credentials is dropped`() {
        setUp()
        remote.duringRead = { setUp("neu") }
        remote.failure = SyncFailure.TOKEN_REJECTED

        sync()

        assertEquals(SyncRecord(), syncing.report.value.record)
    }
}
