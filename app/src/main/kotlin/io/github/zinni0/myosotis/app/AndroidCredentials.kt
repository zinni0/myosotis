package io.github.zinni0.myosotis.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Muss zu res/xml/data_extraction_rules.xml passen. */
const val CREDENTIALS_PREFERENCES = "credentials"

private const val KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "credentials"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128

fun Context.credentialStore(): CredentialStore {
    val preferences = getSharedPreferences(CREDENTIALS_PREFERENCES, Context.MODE_PRIVATE)
    val storage =
        object : SealedStorage {
            override fun read() = preferences.getString("sealed", null)

            // Sofort geschrieben, damit ein Fehlschlag gemeldet werden kann.
            override fun write(value: String?) = preferences.edit().putString("sealed", value).commit()
        }
    return CredentialStore(KeystoreBox(), storage)
}

/** AES-GCM mit einem Schlüssel aus dem Android Keystore, vor dem Chiffrat steht die Nonce. */
private class KeystoreBox : SecretBox {
    /** Jedes Speichern bekommt einen neuen Schlüssel, ein unbrauchbar gewordener stört so nicht. */
    override fun seal(plain: ByteArray): ByteArray? =
        guarded {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, newKey())
            cipher.iv + cipher.doFinal(plain)
        }

    override fun open(sealed: ByteArray): ByteArray? {
        if (sealed.size < NONCE_BYTES + TAG_BITS / Byte.SIZE_BITS) return null
        return guarded {
            val keystore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            val key = keystore.getKey(KEY_ALIAS, null) as? SecretKey ?: return@guarded null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, NONCE_BYTES))
            cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
        }
    }

    private fun newKey(): SecretKey {
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val spec =
            KeyGenParameterSpec
                .Builder(KEY_ALIAS, purposes)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        return KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    private fun guarded(action: () -> ByteArray?): ByteArray? =
        try {
            action()
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: ProviderException) {
            null
        }
}
