@file:OptIn(ExperimentalUnsignedTypes::class)

package com.cbgm.sparrow.core.crypto.keychain

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.security.KeychainItem
import com.ionspin.kotlin.crypto.aead.AuthenticatedEncryptionWithAssociatedData
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Encrypts secrets with a random key that lives only in the device-only Keychain (XChaCha20-Poly1305): what an
 * Android Keystore wrapping key does on Android. The ciphertext can be stored anywhere; without this device's Keychain
 * key it can never be opened.
 */
class KeychainKeyCipher(
    service: String
) {
    private val keychain = KeychainItem(service = service, account = KEY_ACCOUNT)
    private val mutex = Mutex()

    class Sealed(
        val nonce: ByteArray,
        val ciphertext: ByteArray
    )

    fun hasKey(): Boolean = keychain.read()?.also { key -> key.fill(0) } != null

    /** Encrypts [plaintext]; creates the Keychain key on first use. */
    suspend fun encrypt(plaintext: ByteArray, associatedData: ByteArray): Sealed {
        SodiumRuntime.initialize().getOrThrow()
        val key = mutex.withLock { keychain.read() ?: createKey() }
        val nonce = LibsodiumRandom.buf(NONCE_SIZE)
        val sodiumKey = key.toUByteArray()
        val message = plaintext.toUByteArray()
        return try {
            val ciphertext = AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfEncrypt(
                message = message,
                associatedData = associatedData.toUByteArray(),
                nonce = nonce,
                key = sodiumKey
            )
            Sealed(nonce = nonce.toByteArray(), ciphertext = ciphertext.toByteArray())
        } finally {
            key.fill(0)
            sodiumKey.fill(0U)
            message.fill(0U)
        }
    }

    /** The opened secret; null when the Keychain key is gone or the ciphertext does not open with it. */
    suspend fun decrypt(sealed: Sealed, associatedData: ByteArray): ByteArray? {
        SodiumRuntime.initialize().getOrThrow()
        if (sealed.nonce.size != NONCE_SIZE || sealed.ciphertext.size < TAG_SIZE) return null
        val key = keychain.read() ?: return null
        val sodiumKey = key.toUByteArray()
        return try {
            val opened = AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfDecrypt(
                ciphertextAndTag = sealed.ciphertext.toUByteArray(),
                associatedData = associatedData.toUByteArray(),
                nonce = sealed.nonce.toUByteArray(),
                key = sodiumKey
            )
            opened.toByteArray().also { opened.fill(0U) }
        } catch (_: Exception) {
            null
        } finally {
            key.fill(0)
            sodiumKey.fill(0U)
        }
    }

    fun deleteKey() {
        keychain.delete()
    }

    private fun createKey(): ByteArray {
        val random = LibsodiumRandom.buf(KEY_SIZE)
        val key = random.toByteArray()
        random.fill(0U)
        keychain.write(key)
        return key
    }

    private fun ByteArray.toUByteArray(): UByteArray = UByteArray(size) { index -> this[index].toUByte() }

    private fun UByteArray.toByteArray(): ByteArray = ByteArray(size) { index -> this[index].toByte() }

    private companion object {
        const val KEY_ACCOUNT = "wrapping-key"
        const val KEY_SIZE = 32
        const val NONCE_SIZE = 24
        const val TAG_SIZE = 16
    }
}
