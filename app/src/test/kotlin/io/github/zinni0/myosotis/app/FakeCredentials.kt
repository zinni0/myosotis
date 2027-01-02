package io.github.zinni0.myosotis.app

/** Statt des Keystores: je Schlüssel umkehrbar verfälscht. */
class FakeBox : SecretBox {
    val keys = mutableMapOf<String, Int>()
    var broken = false
    private var created = 0

    override fun seal(
        alias: String,
        plain: ByteArray,
    ): ByteArray? {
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

    override fun read() = value

    override fun write(value: String?): Boolean {
        this.value = value
        if (!failing) persisted = value
        return !failing
    }
}
