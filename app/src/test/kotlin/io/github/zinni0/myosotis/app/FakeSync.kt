package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.RemoteFile
import io.github.zinni0.myosotis.core.RemoteStore
import io.github.zinni0.myosotis.core.SyncException
import io.github.zinni0.myosotis.core.SyncFailure
import io.github.zinni0.myosotis.core.TaskCipher
import io.github.zinni0.myosotis.core.TaskJson
import java.util.concurrent.CountDownLatch

internal val SYNC_PASSWORD = "p".repeat(MIN_PASSWORD_LENGTH)

internal class FakeRemote : RemoteStore {
    var content: ByteArray? = null
    var failure: SyncFailure? = null
    var reads = 0
    var repository = "7"

    /** Läuft beim Lesen, also mitten im Abgleich. */
    var duringRead: () -> Unit = {}

    override fun id() = repository

    override fun read(): RemoteFile? {
        reads++
        duringRead()
        failure?.let { throw SyncException(it) }
        return content?.let { RemoteFile(it, "1") }
    }

    override fun write(
        content: ByteArray,
        previous: String?,
    ): Boolean {
        this.content = content
        return true
    }

    fun tasks() = TaskJson.decode(TaskCipher.decrypt(content!!, SYNC_PASSWORD.toCharArray()).decodeToString())
}

internal class FakeSyncMemory : SyncMemory {
    /** Hält das nächste Speichern an, bis er geöffnet wird. */
    var gate: CountDownLatch? = null

    override var record = SyncRecord()
        set(value) {
            val waiting = gate
            gate = null
            waiting?.await()
            field = value
        }
}
