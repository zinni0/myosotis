package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneOffset
import kotlin.io.path.createDirectories
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText
import kotlin.io.path.writeText

private val PASSWORD = "correct horse battery".toCharArray()
private val LATER = Instant.parse("2026-02-01T00:00:00Z")

class SyncTest {
    @TempDir
    lateinit var directory: Path

    private val remote = FakeRemote()
    private val phone by lazy { Device("phone") }

    private inner class Device(
        name: String,
        var password: CharArray = PASSWORD,
    ) : LocalTasks {
        var tasks = emptyList<Task>()
        var beforeUpdate: () -> Unit = {}
        var failingUpdate = false
        val states: Path = directory.resolve(name)
        val baseFile: Path = states.resolve("sync-base-7.json")

        override fun read() = tasks

        override fun update(change: (List<Task>) -> List<Task>) {
            beforeUpdate()
            if (failingUpdate) throw SyncException(SyncFailure.LOCAL_SAVE_FAILED)
            tasks = change(tasks)
        }

        fun sync() = Sync(remote, this, states, ZoneOffset.UTC).run(password)

        fun base() = TaskStore(baseFile).load()

        fun change(
            id: String,
            change: (Task) -> Task,
        ) {
            tasks = tasks.map { if (it.id == id) change(it).copy(updatedAt = LATER) else it }
        }

        fun delete(id: String) = change(id) { it.copy(deletedAt = LATER) }
    }

    private fun named(id: String) = task().copy(id = id, title = id)

    private fun remoteTasks() = TaskJson.decode(TaskCipher.decrypt(remote.content!!, PASSWORD).decodeToString())

    private fun fileId() = TaskJson.decodeFile(TaskCipher.decrypt(remote.content!!, PASSWORD).decodeToString()).fileId

    /** Eine Änderung der bestehenden Datei von anderswo. */
    private fun change(vararg tasks: Task) = remote.put(seal(TaskJson.encode(tasks.toList(), fileId())))

    private fun seal(text: String) = TaskCipher.encrypt(text.toByteArray(), PASSWORD)

    private fun failure(device: Device) = assertThrows(SyncException::class.java) { device.sync() }.failure

    @Test
    fun `a missing file is created, encrypted`() {
        phone.tasks = listOf(named("a"))

        phone.sync()

        assertEquals(phone.tasks, remoteTasks())
        assertEquals(phone.tasks, phone.base())
        assertFalse(remote.content!!.decodeToString().contains("title"))
    }

    @Test
    fun `an empty state creates the file too`() {
        phone.sync()

        assertEquals(emptyList<Task>(), remoteTasks())
    }

    @Test
    fun `a fresh installation gets the tasks back without deleting any`() {
        phone.tasks = listOf(named("a"), named("b"))
        phone.sync()
        phone.delete("b")
        phone.sync()

        val fresh = Device("fresh")
        fresh.tasks = listOf(named("c"))
        fresh.sync()

        assertEquals(setOf("a", "b", "c"), fresh.tasks.map { it.id }.toSet())
        assertNull(fresh.tasks.first { it.id == "a" }.deletedAt)
        assertNotNull(fresh.tasks.first { it.id == "b" }.deletedAt)
        assertEquals(fresh.tasks, remoteTasks())
    }

    @Test
    fun `changes of both sides and deletions arrive`() {
        val laptop = Device("laptop")
        phone.tasks = listOf(named("a"), named("b"))
        phone.sync()
        laptop.sync()

        laptop.change("a") { it.copy(title = "vom PC") }
        laptop.sync()
        phone.delete("b")
        phone.sync()
        laptop.sync()

        assertEquals(phone.tasks, laptop.tasks)
        assertEquals("vom PC", phone.tasks.first { it.id == "a" }.title)
        assertNotNull(laptop.tasks.first { it.id == "b" }.deletedAt)
    }

    @Test
    fun `nothing is uploaded without a change`() {
        phone.tasks = listOf(named("a"))
        phone.sync()
        phone.sync()

        assertEquals(1, remote.writes)
    }

    @Test
    fun `a change in between is fetched and merged`() {
        phone.tasks = listOf(named("a"))
        remote.beforeWrite = {
            remote.beforeWrite = {}
            remote.put(seal(TaskJson.encode(listOf(named("b")))))
        }

        phone.sync()

        assertEquals(setOf("a", "b"), remoteTasks().map { it.id }.toSet())
        assertEquals(setOf("a", "b"), phone.tasks.map { it.id }.toSet())
    }

    @Test
    fun `it gives up after too many conflicts`() {
        phone.tasks = listOf(named("a"))
        var others = 0
        remote.beforeWrite = { remote.put(seal(TaskJson.encode(listOf(named("x${others++}"))))) }

        assertEquals(SyncFailure.CONFLICT, failure(phone))
        assertEquals(5, others)
        assertEquals(listOf(named("a")), phone.tasks)
        assertEquals(emptyList<Task>(), phone.base())
    }

    @Test
    fun `changes made while syncing are kept and uploaded next time`() {
        phone.tasks = listOf(named("a"), named("b"))
        phone.sync()
        Device("laptop").apply {
            sync()
            change("a") { it.copy(title = "vom PC") }
            sync()
        }
        phone.beforeUpdate = {
            phone.beforeUpdate = {}
            phone.delete("b")
            phone.tasks += named("c")
        }

        phone.sync()

        assertEquals(listOf("vom PC", "b", "c"), phone.tasks.map { it.title })
        assertNotNull(phone.tasks[1].deletedAt)
        phone.sync()
        assertEquals(phone.tasks, remoteTasks())
    }

    @Test
    fun `an abort after the upload loses nothing and revives no deletion`() {
        val laptop = Device("laptop")
        phone.tasks = listOf(named("a"))
        phone.sync()
        laptop.sync()
        laptop.tasks += named("pc")
        laptop.sync()
        phone.tasks += named("handy")
        phone.delete("a")
        phone.failingUpdate = true

        assertEquals(SyncFailure.LOCAL_SAVE_FAILED, failure(phone))
        phone.failingUpdate = false
        // Was vor dem Abbruch hochgeladen wurde, lässt sich weiter löschen.
        phone.delete("handy")
        phone.sync()

        assertEquals(setOf("a", "pc", "handy"), phone.tasks.map { it.id }.toSet())
        assertNotNull(phone.tasks.first { it.id == "a" }.deletedAt)
        assertNotNull(phone.tasks.first { it.id == "handy" }.deletedAt)
        assertNull(phone.tasks.first { it.id == "pc" }.deletedAt)
    }

    @Test
    fun `an abort after taking over the result keeps later deletions`() {
        val laptop = Device("laptop")
        laptop.tasks = listOf(named("pc"))
        laptop.sync()
        // Bricht ab, nachdem lokal gespeichert ist, aber bevor der Stand gemerkt wird.
        val aborting =
            object : LocalTasks by phone {
                override fun update(change: (List<Task>) -> List<Task>) {
                    phone.update(change)
                    throw SyncException(SyncFailure.LOCAL_SAVE_FAILED)
                }
            }
        assertThrows(SyncException::class.java) {
            Sync(remote, aborting, phone.states, ZoneOffset.UTC).run(PASSWORD)
        }

        phone.delete("pc")
        phone.sync()

        assertNotNull(remoteTasks().single().deletedAt)
        assertNotNull(phone.tasks.single().deletedAt)
    }

    @Test
    fun `a file keeps its id until it is created anew`() {
        phone.tasks = listOf(named("a"))
        phone.sync()
        val first = fileId()
        phone.change("a") { it.copy(title = "neu") }
        phone.sync()
        assertEquals(first, fileId())

        remote.delete()
        phone.sync()

        assertNotEquals(first, fileId())
    }

    @Test
    fun `a file without an id gets one`() {
        remote.put(seal(TaskJson.encode(listOf(named("a")))))

        phone.sync()

        assertNotNull(fileId())
        assertEquals(listOf(named("a")), phone.tasks)
    }

    @Test
    fun `a file created anew with the same password deletes nothing`() {
        val other = Device("other")
        phone.tasks = listOf(named("a"))
        phone.sync()
        other.sync()
        // Das andere Gerät hat einen alten Stand, in dem "a" gelöscht ist.
        other.delete("a")
        other.sync()
        phone.sync()
        phone.change("a") { it.copy(deletedAt = null) }
        phone.sync()
        remote.delete()
        other.sync()

        phone.sync()

        assertNull(phone.tasks.single().deletedAt)
    }

    @Test
    fun `a file created anew with another password deletes nothing`() {
        val other = Device("other")
        phone.tasks = listOf(named("a"), named("b"))
        phone.sync()
        other.sync()
        // Das andere Gerät hat einen alten Stand, in dem "a" gelöscht ist.
        other.delete("a")
        other.sync()
        phone.sync()
        phone.change("a") { it.copy(deletedAt = null) }
        phone.sync()
        remote.delete()
        val password = "another horse battery".toCharArray()
        other.password = password
        other.sync()
        phone.password = password

        phone.sync()

        assertNull(phone.tasks.first { it.id == "a" }.deletedAt)
        assertEquals(setOf("a", "b"), phone.tasks.map { it.id }.toSet())
    }

    @Test
    fun `a deleted file is filled again without deleting anything`() {
        phone.tasks = listOf(named("a"))
        phone.sync()
        remote.delete()

        phone.sync()

        assertEquals(listOf(named("a")), remoteTasks())
        assertEquals(listOf(named("a")), phone.tasks)
    }

    @Test
    fun `another repository starts without the common state`() {
        phone.tasks = listOf(named("a"))
        phone.sync()
        remote.repository = "8"
        change(named("a").copy(deletedAt = LATER, updatedAt = LATER))

        phone.sync()

        assertNull(phone.tasks.single().deletedAt)
        assertEquals(
            listOf("sync-base-8.json"),
            phone.states
                .listDirectoryEntries()
                .map {
                    "${it.fileName}"
                },
        )
    }

    @Test
    fun `a failed access removes no common state`() {
        phone.tasks = listOf(named("a"))
        phone.sync()
        remote.repository = "8"
        phone.password = "wrong horse battery".toCharArray()

        assertEquals(SyncFailure.UNDECRYPTABLE, failure(phone))

        assertEquals(listOf(named("a")), phone.base())
    }

    private fun assertUntouched(
        content: ByteArray,
        expected: SyncFailure,
    ) {
        remote.put(content)
        phone.tasks = listOf(named("a"))

        assertEquals(expected, failure(phone))
        assertArrayEquals(content, remote.content)
        assertEquals(0, remote.writes)
        assertEquals(listOf(named("a")), phone.tasks)
    }

    @Test
    fun `a wrong password overwrites nothing`() {
        phone.password = "wrong horse battery".toCharArray()

        assertUntouched(seal(TaskJson.encode(emptyList())), SyncFailure.UNDECRYPTABLE)
    }

    @Test
    fun `plaintext is not overwritten`() = assertUntouched("{}".toByteArray(), SyncFailure.UNKNOWN_FORMAT)

    @Test
    fun `a newer format is not overwritten`() =
        assertUntouched(seal("""{"version":2,"tasks":[],"neu":1}"""), SyncFailure.NEWER_FORMAT)

    @Test
    fun `a damaged content is not overwritten`() = assertUntouched(seal("kaputt"), SyncFailure.DAMAGED)

    @Test
    fun `duplicate ids are not overwritten`() =
        assertUntouched(seal(TaskJson.encode(listOf(named("b"), named("b")))), SyncFailure.DAMAGED)

    @Test
    fun `a damaged common state stops the sync until it is dropped`() {
        phone.states.createDirectories()
        phone.baseFile.writeText("kaputt")

        phone.tasks = listOf(named("a"))
        assertEquals(SyncFailure.BASE_DAMAGED, failure(phone))
        assertEquals("kaputt", phone.baseFile.readText())
        assertEquals(0, remote.writes)

        Sync.forget(phone.states)
        phone.sync()

        assertEquals(listOf(named("a")), remoteTasks())
        assertEquals(listOf(named("a")), phone.tasks)
    }
}
