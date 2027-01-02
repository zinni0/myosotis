package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.SyncFailure
import io.github.zinni0.myosotis.core.TaskCipher
import io.github.zinni0.myosotis.core.TaskJson
import io.github.zinni0.myosotis.core.TaskStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeText

class AppModelTest {
    @TempDir
    lateinit var directory: Path

    private val alarms = FakeAlarms()
    private val setting =
        object : WeeksSetting {
            override var weeks: Int? = null
        }

    private val editorMemory =
        object : EditorMemory {
            override var editor: Editor? = null
        }

    private val digestSetting =
        object : DigestSetting {
            override var times = DigestTimes()
        }

    private var clock = NOW
    private val notifications = FakeNotifications()

    private val storage = FakeStorage()
    private val box = FakeBox()

    private val remote = FakeRemote()
    private val syncMemory = FakeSyncMemory()
    private var soon = 0
    private var hourly = 0
    private val scheduler =
        object : SyncScheduler {
            override fun soon() {
                soon++
            }

            override fun hourly() {
                hourly++
            }
        }

    private val model by lazy { newModel() }

    private fun newModel(): AppModel {
        val repository = TaskRepository(TaskStore(directory.resolve("tasks.json")))
        val reminders =
            ReminderScheduling(repository, alarms, notifications, FakeMemory(), { ZONE }, digestSetting::times)
        val credentials = CredentialStore(box, storage)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val syncing =
            Syncing(
                credentials,
                repository,
                directory,
                { remote },
                syncMemory,
                reminders,
                { clock },
                { ZONE },
                scope,
                Dispatchers.Unconfined,
            )
        return AppModel(
            repository,
            {
                clock
            },
            { ZONE },
            reminders,
            setting,
            editorMemory,
            digestSetting,
            credentials,
            syncing,
            scheduler,
            scope,
        )
    }

    private val state get() = model.state.value

    private fun addTask(title: String) {
        model.add()
        model.change(state.editor!!.draft.copy(title = title))
        model.save()
    }

    @Test
    fun `sync credentials are set up and removed`() =
        runBlocking {
            val password = "p".repeat(MIN_PASSWORD_LENGTH)
            assertNull(state.sync)
            model.loadSync()
            assertEquals(SyncSetup.NONE, state.sync)

            assertEquals(CredentialProblem.PASSWORDS_DIFFER, model.setUpSync("token", password, "${password}q").await())
            assertEquals(SyncSetup.NONE, state.sync)
            assertNull(model.setUpSync("token", password, password).await())
            assertEquals(SyncSetup.READY, state.sync)

            model.removeSync().join()
            assertEquals(SyncSetup.NONE, state.sync)
        }

    @Test
    fun `keystore and storage are not used on the calling thread`() {
        val password = "p".repeat(MIN_PASSWORD_LENGTH)
        val caller = Thread.currentThread()

        runBlocking {
            assertNull(model.state.value.sync)
            model.setUpSync("token", password, password).await()
            model.loadSync()
            model.removeSync().join()
        }

        assertTrue(box.threads.isNotEmpty() && storage.threads.isNotEmpty())
        assertFalse(caller in box.threads + storage.threads)
    }

    @Test
    fun `a failed removal of the credentials is reported`() {
        val password = "p".repeat(MIN_PASSWORD_LENGTH)
        runBlocking { model.setUpSync("token", password, password).await() }
        storage.failing = true

        runBlocking { model.removeSync().join() }
        assertTrue(state.syncRemoveFailed)
        assertEquals(SyncSetup.READY, state.sync)
        assertEquals(1, box.keys.size)

        storage.failing = false
        runBlocking { model.removeSync().join() }
        assertFalse(state.syncRemoveFailed)
        assertEquals(SyncSetup.NONE, state.sync)
    }

    @Test
    fun `a failed removal keeps the hint about an unreadable file`() {
        directory.resolve("tasks.json").toFile().writeText("kaputt")
        model.refresh()
        storage.failing = true

        runBlocking { model.removeSync().join() }

        assertEquals(Problem.UNREADABLE, state.problem)
        assertTrue(state.syncRemoveFailed)
    }

    @Test
    fun `removing waits for a running save`() =
        runBlocking {
            val password = "p".repeat(MIN_PASSWORD_LENGTH)
            // Hält das Speichern außerhalb der Sperre des CredentialStore an, nur der syncMutex schützt hier.
            val gate = CountDownLatch(1)
            syncMemory.gate = gate
            val save = model.setUpSync("token", password, password)
            while (syncMemory.gate != null) delay(1)
            val remove = model.removeSync()

            assertNull(withTimeoutOrNull(500) { remove.join() })
            assertNotNull(storage.value)
            gate.countDown()
            joinAll(save, remove)

            assertEquals(SyncSetup.NONE, state.sync)
            assertNull(storage.value)
        }

    @Test
    fun `saving finishes although nobody waits for it any more`() =
        runBlocking {
            val password = "p".repeat(MIN_PASSWORD_LENGTH)
            box.gate = CountDownLatch(1)
            val save = model.setUpSync("token", password, password)
            val dialog = launch(start = CoroutineStart.UNDISPATCHED) { save.await() }

            dialog.cancel()
            box.gate?.countDown()
            save.join()

            assertEquals(SyncSetup.READY, state.sync)
        }

    @Test
    fun `the outcome of saving stays when the screen is rebuilt`() =
        runBlocking {
            val password = "p".repeat(MIN_PASSWORD_LENGTH)
            model.enterCredentials()
            box.gate = CountDownLatch(1)
            val save = model.setUpSync("token", password, password)
            assertEquals(CredentialEntry(saving = true), state.credentialEntry)
            model.cancelCredentials()
            assertNotNull(state.credentialEntry)
            box.broken = true
            box.gate?.countDown()
            save.await()

            model.enterCredentials()
            assertEquals(CredentialEntry(problem = CredentialProblem.SAVE_FAILED), state.credentialEntry)

            box.broken = false
            model.setUpSync("token", password, password).await()
            assertNull(state.credentialEntry)
        }

    @Test
    fun `saving the credentials syncs and the list follows`() =
        runBlocking {
            val tasks = listOf(task())
            remote.content = TaskCipher.encrypt(TaskJson.encode(tasks).toByteArray(), SYNC_PASSWORD.toCharArray())

            model.setUpSync("token", SYNC_PASSWORD, SYNC_PASSWORD).await()
            withTimeout(30_000) { model.state.first { it.tasks.isNotEmpty() && !it.syncReport.running } }

            assertEquals(listOf("1"), state.tasks.map { it.id })
            assertEquals(SyncRecord(NOW), state.syncReport.record)

            remote.failure = SyncFailure.OFFLINE
            model.syncNow()
            withTimeout(30_000) { model.state.first { it.syncReport.record.failure != null } }

            model.removeSync().join()
            assertEquals(SyncRecord(), state.syncReport.record)
        }

    @Test
    fun `resetting the damaged state syncs again`() =
        runBlocking {
            model.setUpSync("token", SYNC_PASSWORD, SYNC_PASSWORD).await()
            withTimeout(30_000) { model.state.first { it.syncReport.record.lastSuccess != null } }
            directory.resolve("sync-base-7.json").writeText("kaputt")
            model.syncNow()
            withTimeout(30_000) { model.state.first { it.syncReport.record.failure == SyncFailure.BASE_DAMAGED } }

            model.resetSyncState()

            withTimeout(30_000) { model.state.first { it.syncReport.record.failure == null } }
            assertEquals(SyncRecord(NOW), state.syncReport.record)
        }

    @Test
    fun `changes and opening the app ask for a sync`() {
        model.startSync()
        assertEquals(1 to 1, soon to hourly)

        addTask("neu")

        assertEquals(2, soon)
    }

    @Test
    fun `saving the editor keeps what the sync changed meanwhile`() {
        addTask("alt")
        val id = state.tasks.single().id
        model.edit(id)
        TaskRepository(TaskStore(directory.resolve("tasks.json")))
            .update { tasks -> tasks.map { it.copy(title = "vom PC") } }

        model.change(state.editor!!.draft.copy(notes = "vom Handy"))
        model.save()

        assertEquals("vom PC" to "vom Handy", state.tasks.single().let { it.title to it.notes })
    }

    @Test
    fun `a task can be added, edited, completed and deleted`() {
        addTask("neu")
        val id = state.tasks.single().id
        assertNull(state.editor)

        model.edit(id)
        model.change(state.editor!!.draft.copy(title = "anders"))
        model.save()
        assertEquals("anders", state.tasks.single().title)

        model.complete(id)
        assertEquals(NOW, state.tasks.single().doneAt)

        model.edit(id)
        model.delete()
        assertEquals(emptyList<Any>(), state.tasks)
        assertNull(state.editor)
    }

    @Test
    fun `alarms follow the tasks`() {
        model.add()
        model.change(state.editor!!.draft.copy(title = "neu", priority = Priority.MUST))
        model.save()
        val id = state.tasks.single().id
        assertEquals(setOf(id), alarms.set.keys)

        model.complete(id)

        assertEquals(emptySet<String>(), alarms.set.keys)
    }

    @Test
    fun `postponements are counted for the chosen weeks`() {
        addTask("neu")
        model.edit(state.tasks.single().id)
        model.change(state.editor!!.draft.copy(remindFrom = due("2026-03-09")))
        model.save()
        assertEquals(1, state.postponements(state.tasks.single()))

        model.selectWeeks(12)

        assertEquals(12, state.weeks)
        assertEquals(12, setting.weeks)
    }

    @Test
    fun `the digest times can be changed`() {
        val times = DigestTimes(LocalTime.of(6, 30), LocalTime.of(20, 0))

        model.selectDigestTimes(times)

        assertEquals(times, digestSetting.times)
        assertEquals(times, state.digestTimes)
        assertEquals(Instant.parse("2026-03-02T20:00:00Z"), alarms.digestAlarm)

        model.selectDigestTimes(DigestTimes(LocalTime.of(21, 0), LocalTime.of(20, 0)))
        assertEquals(times, digestSetting.times)
        assertEquals(Problem.DIGEST_TIMES, state.problem)
    }

    @Test
    fun `missed tasks show how long they are open without counting as postponed`() {
        model.add()
        model.change(state.editor!!.draft.copy(title = "alt", remindFrom = due("2026-02-27")))
        model.save()
        val task = state.tasks.single()

        assertEquals(3, state.daysOpen(task))
        assertEquals(0, state.postponements(task))

        model.complete(task.id)
        assertEquals(0, state.daysOpen(state.tasks.single()))
    }

    @Test
    fun `done tasks are listed apart from open ones`() {
        addTask("offen")
        addTask("fertig")

        model.complete(state.tasks.first { it.title == "fertig" }.id)

        assertEquals(listOf("offen"), state.todayList.today.map { it.title })
        assertEquals(listOf("fertig"), state.todayList.done.map { it.title })
    }

    @Test
    fun `not today moves a task to later and counts as postponed`() {
        addTask("gießen")
        val id = state.tasks.single().id
        assertEquals(true, state.canSkip(state.tasks.single()))

        model.skipToday(id)

        val task = state.tasks.single()
        assertEquals(listOf("gießen"), state.todayList.later.map { it.title })
        assertEquals(due("2026-03-03").date, state.startsOn(task))
        assertEquals(1, state.postponements(task))
        assertEquals(false, state.canSkip(task))
    }

    @Test
    fun `not today counts from the current day, not the shown one`() {
        addTask("gießen")
        clock = NOW.plusSeconds(86_400)

        model.skipToday(state.tasks.single().id)

        assertEquals(due("2026-03-04").date, state.tasks.single().notBefore)
    }

    @Test
    fun `not today is not offered on an impossible day`() {
        // Der 2. März 2026 ist ein Montag.
        model.add()
        model.change(state.editor!!.draft.copy(title = "a", days = setOf(DayOfWeek.FRIDAY)))
        model.save()

        assertEquals(false, state.canSkip(state.tasks.single()))
        assertEquals(due("2026-03-06").date, state.startsOn(state.tasks.single()))
    }

    @Test
    fun `completing and not today can be undone, also after a restart`() {
        addTask("gießen")
        val before = state.tasks.single()

        model.complete(before.id)
        model.undo(state.undoOffer!!)
        assertEquals(before.copy(updatedAt = NOW), state.tasks.single())

        model.skipToday(before.id)
        val restarted = newModel().apply { refresh() }
        restarted.undoSkip(
            restarted.state.value.tasks
                .single(),
        )
        assertEquals(
            before.copy(updatedAt = NOW),
            restarted.state.value.tasks
                .single(),
        )
    }

    @Test
    fun `an outdated offer does not undo a later action`() {
        addTask("gießen")
        val id = state.tasks.single().id
        model.skipToday(id)
        val offer = state.undoOffer!!
        clock = NOW.plusSeconds(86_400)
        model.complete(id)

        model.undo(offer)

        assertNotNull(state.tasks.single().doneAt)

        model.reopen(state.tasks.single())
        assertNull(state.tasks.single().doneAt)
    }

    @Test
    fun `subtasks can be added, checked, and the check undone`() {
        addTask("gießen")
        val id = state.tasks.single().id
        model.addSubtask(id, "Kakteen")
        model.addSubtask(id, "Farn")
        val (cactus, fern) = state.tasks.single().subtasks

        model.checkSubtask(id, cactus.id)
        assertEquals(UndoKind.CHECKED, state.undoOffer?.kind)
        assertEquals(
            listOf("Farn"),
            state.tasks
                .single()
                .subtasks
                .map { it.title },
        )

        model.checkSubtask(id, fern.id)
        assertEquals(UndoKind.DONE, state.undoOffer?.kind)
        assertNotNull(state.tasks.single().doneAt)

        model.undo(state.undoOffer!!)
        assertNull(state.tasks.single().doneAt)
        assertEquals(
            listOf("Farn"),
            state.tasks
                .single()
                .subtasks
                .map { it.title },
        )
    }

    @Test
    fun `a notification stays until the round is done`() {
        addTask("gießen")
        val id = state.tasks.single().id
        model.addSubtask(id, "Kakteen")
        model.addSubtask(id, "Farn")
        val (cactus, fern) = state.tasks.single().subtasks
        notifications.shown += id

        model.checkSubtask(id, cactus.id)
        model.undo(state.undoOffer!!)
        model.uncheckSubtask(id, cactus.id)
        assertEquals(setOf(id), notifications.shown)

        model.checkSubtask(
            id,
            state.tasks
                .single()
                .subtasks
                .first()
                .id,
        )
        model.checkSubtask(id, fern.id)
        assertEquals(emptySet<String>(), notifications.shown)
    }

    @Test
    fun `invalid input keeps the editor open and shows errors`() {
        addTask("")

        assertEquals(true, state.editor?.showErrors)
        assertEquals(emptyList<Any>(), state.tasks)
    }

    @Test
    fun `an unreadable file is shown as problem`() {
        directory.resolve("tasks.json").writeText("kaputt")

        model.refresh()

        assertEquals(Problem.UNREADABLE, state.problem)
        assertEquals(due("2026-03-02").date, state.today)
    }

    @Test
    fun `the draft survives the end of the process`() {
        model.add()
        model.change(state.editor!!.draft.copy(title = "halb fertig"))

        assertEquals(state.editor, newModel().state.value.editor)

        model.close()
        assertNull(newModel().state.value.editor)
    }

    @Test
    fun `a passing read error keeps the draft`() {
        model.add()
        val file = directory.resolve("tasks.json")
        file.writeText("kaputt")
        model.refresh()
        assertNotNull(state.editor)
        assertEquals(Problem.UNREADABLE, state.problem)

        file.deleteExisting()
        model.refresh()
        assertNull(state.problem)
        assertNotNull(state.editor)
    }

    @Test
    fun `the draft survives a refresh`() {
        model.add()

        model.refresh()

        assertNotNull(state.editor)
    }
}
