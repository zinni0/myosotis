package io.github.zinni0.myosotis.app

import java.util.concurrent.CountDownLatch

/** Statt des Keystores: je Schlüssel umkehrbar verfälscht. */
class FakeBox : SecretBox {
    val keys = mutableMapOf<String, Int>()
    var broken = false
    val threads = mutableSetOf<Thread>()

    /** Hält das Verschlüsseln an, bis er geöffnet wird. */
    var gate: CountDownLatch? = null
    private var created = 0

    override fun seal(
        alias: String,
        plain: ByteArray,
    ): ByteArray? {
        threads += Thread.currentThread()
        gate?.await()
        val key = ++created
        keys[alias] = key
        return if (broken) null else byteArrayOf(key.toByte()) + flip(plain, key)
    }

    override fun open(
        alias: String,
        sealed: ByteArray,
    ): ByteArray? {
        val key = keys[alias] ?: return null
        if (broken || sealed.firstOrNull() != key.toByte()) return null
        return flip(sealed.copyOfRange(1, sealed.size), key)
    }

    override fun keepOnly(alias: String?) {
        keys.keys.retainAll { it == alias }
    }

    private fun flip(
        bytes: ByteArray,
        key: Int,
    ) = ByteArray(bytes.size) { (bytes[it].toInt() xor (0x5A + key)).toByte() }
}

/** Wie `SharedPreferences`: Auch ein gescheitertes Schreiben ändert, was [read] liefert. */
class FakeStorage : SealedStorage {
    var value: String? = null

    /** Was einen Neustart übersteht. */
    var persisted: String? = null
        private set
    var failing = false
    val threads = mutableSetOf<Thread>()

    override fun read(): String? {
        threads += Thread.currentThread()
        return value
    }

    override fun write(value: String?): Boolean {
        threads += Thread.currentThread()
        this.value = value
        if (!failing) persisted = value
        return !failing
    }
}
