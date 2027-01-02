package io.github.zinni0.myosotis.core

internal class FakeRemote : RemoteStore {
    var content: ByteArray? = null
        private set
    var writes = 0
        private set
    var beforeWrite: () -> Unit = {}
    var repository = "7"
    private var revision = 0

    fun delete() {
        content = null
    }

    /** Eine Änderung von anderswo. */
    fun put(value: ByteArray) {
        content = value
        revision++
    }

    override fun id() = repository

    override fun read() = content?.let { RemoteFile(it, "$revision") }

    override fun write(
        content: ByteArray,
        previous: String?,
    ): Boolean {
        beforeWrite()
        if (previous != this.content?.let { "$revision" }) return false
        writes++
        put(content)
        return true
    }
}
