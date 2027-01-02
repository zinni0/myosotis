package io.github.zinni0.myosotis.app

/** Statt des Keystores: umkehrbar verfälscht, mit wechselbarem Schlüssel. */
class FakeBox : SecretBox {
    var key = 0x5A
    var broken = false

    override fun seal(plain: ByteArray): ByteArray? = if (broken) null else byteArrayOf(key.toByte()) + flip(plain)

    override fun open(sealed: ByteArray): ByteArray? =
        if (broken || sealed.firstOrNull() != key.toByte()) null else flip(sealed.copyOfRange(1, sealed.size))

    private fun flip(bytes: ByteArray) = ByteArray(bytes.size) { (bytes[it].toInt() xor key).toByte() }
}

class FakeStorage : SealedStorage {
    var value: String? = null
    var failing = false

    override fun read() = value

    override fun write(value: String?): Boolean {
        if (failing) return false
        this.value = value
        return true
    }
}
