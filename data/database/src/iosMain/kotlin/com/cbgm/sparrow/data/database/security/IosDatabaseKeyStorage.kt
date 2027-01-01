@file:OptIn(ExperimentalUnsignedTypes::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.data.database.security

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.security.KeychainItem
import com.ionspin.kotlin.crypto.aead.AuthenticatedEncryptionWithAssociatedData
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.withContext
import platform.Foundation.NSCondition
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

/**
 * The iOS counterpart of AndroidDatabaseKeyStorage. The random database key lives in the device-only Keychain (the
 * Keychain is the protection layer the Android Keystore is there). While the key is bound to the App Lock pattern, the
 * Keychain holds the key encrypted with the pattern key (XChaCha20-Poly1305): the database then opens only after
 * [unlock], and [awaitKey] waits for it.
 *
 * Keychain content: `0x00 key` (not bound) or `0x01 salt nonce encryptedKey` (bound to a pattern).
 */
internal class IosDatabaseKeyStorage(
    private val keychain: KeychainItem = KeychainItem(service = KEYCHAIN_SERVICE, account = KEYCHAIN_ACCOUNT)
) : DatabaseKeyProtection {
    private val condition = NSCondition()
    private var key: ByteArray? = null

    /**
     * The database key. Returns at once when it is not bound to a pattern, waits for [unlock] when it is, and returns
     * null when there is none.
     */
    fun awaitKey(): ByteArray? =
        locked {
            while (key == null) {
                when (val stored = readStored()) {
                    null -> return@locked null
                    is StoredKey.Plain -> key = stored.key
                    is StoredKey.Bound -> condition.wait()
                }
            }
            key?.copyOf()
        }

    /** The key for Sparrow's private files, derived from the database key like on Android; waits like [awaitKey]. */
    fun awaitFileKey(): ByteArray {
        val databaseKey = checkNotNull(awaitKey()) { "The database key is not available" }
        return try {
            hmacSha256(databaseKey, FILE_KEY_LABEL)
        } finally {
            databaseKey.fill(0)
        }
    }

    /** Creates a new random database key, replacing any old one, and stores it without a pattern. */
    fun createKey(): ByteArray =
        locked {
            val newKey = randomBytes(KEY_SIZE)
            keychain.write(byteArrayOf(TYPE_PLAIN) + newKey)
            key = newKey
            newKey.copyOf()
        }

    override suspend fun patternKeySalt(): ByteArray? =
        withContext(ioDispatcher) {
            locked { (readStored() as? StoredKey.Bound)?.salt }
        }

    override suspend fun isUnlocked(): Boolean =
        withContext(ioDispatcher) {
            locked { key != null || readStored() !is StoredKey.Bound }
        }

    override suspend fun unlock(patternKey: ByteArray): Boolean =
        withContext(ioDispatcher) {
            // Before the lock: initializing may suspend and resume on another thread.
            SodiumRuntime.initialize().getOrThrow()
            locked {
                if (key != null) return@locked true
                val stored = readStored() as? StoredKey.Bound ?: return@locked false
                val opened = decrypt(stored, patternKey) ?: return@locked false
                key = opened
                condition.broadcast()
                true
            }
        }

    override suspend fun bindToPattern(patternKey: ByteArray, salt: ByteArray) {
        withContext(ioDispatcher) {
            SodiumRuntime.initialize().getOrThrow()
            locked {
                require(salt.size == SALT_SIZE) { "The pattern salt has an invalid length" }
                val nonce = randomBytes(NONCE_SIZE)
                val encryptedKey = encrypt(keyInMemory(), patternKey, nonce)
                val content = byteArrayOf(TYPE_BOUND) + salt + nonce + encryptedKey
                try {
                    keychain.write(content)
                } finally {
                    content.fill(0)
                }
            }
        }
    }

    override suspend fun unbindFromPattern() {
        withContext(ioDispatcher) {
            locked {
                if (readStored() !is StoredKey.Bound) return@locked
                val content = byteArrayOf(TYPE_PLAIN) + keyInMemory()
                try {
                    keychain.write(content)
                } finally {
                    content.fill(0)
                }
            }
        }
    }

    override suspend fun erase() {
        withContext(ioDispatcher) {
            locked {
                key?.fill(0)
                key = null
                keychain.delete()
            }
        }
    }

    /** The key for rewrapping: the unlocked one, or a new one when none exists yet. */
    private fun keyInMemory(): ByteArray {
        key?.let { return it }
        return when (val stored = readStored()) {
            null -> {
                val newKey = randomBytes(KEY_SIZE)
                keychain.write(byteArrayOf(TYPE_PLAIN) + newKey)
                newKey.also { key = it }
            }
            is StoredKey.Plain -> stored.key.also { key = it }
            is StoredKey.Bound -> error("The database key is still locked")
        }
    }

    private fun readStored(): StoredKey? {
        val content = keychain.read() ?: return null
        return try {
            when {
                content.size == PLAIN_SIZE && content[0] == TYPE_PLAIN -> StoredKey.Plain(content.copyOfRange(1, PLAIN_SIZE))
                content.size == BOUND_SIZE && content[0] == TYPE_BOUND -> StoredKey.Bound(
                    salt = content.copyOfRange(1, 1 + SALT_SIZE),
                    nonce = content.copyOfRange(1 + SALT_SIZE, 1 + SALT_SIZE + NONCE_SIZE),
                    encryptedKey = content.copyOfRange(1 + SALT_SIZE + NONCE_SIZE, BOUND_SIZE)
                )
                else -> null
            }
        } finally {
            content.fill(0)
        }
    }

    /** Needs libsodium initialized ([bindToPattern] does that). */
    private fun encrypt(plainKey: ByteArray, patternKey: ByteArray, nonce: ByteArray): ByteArray {
        val message = plainKey.toUByteArray()
        val sodiumKey = patternKey.toUByteArray()
        return try {
            AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfEncrypt(
                message = message,
                associatedData = PATTERN_ASSOCIATED_DATA.toUByteArray(),
                nonce = nonce.toUByteArray(),
                key = sodiumKey
            ).toByteArray()
        } finally {
            message.fill(0U)
            sodiumKey.fill(0U)
        }
    }

    /** The key opened with [patternKey], or null when it does not fit. Needs libsodium initialized ([unlock] does that). */
    private fun decrypt(stored: StoredKey.Bound, patternKey: ByteArray): ByteArray? {
        val sodiumKey = patternKey.toUByteArray()
        return try {
            AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfDecrypt(
                ciphertextAndTag = stored.encryptedKey.toUByteArray(),
                associatedData = PATTERN_ASSOCIATED_DATA.toUByteArray(),
                nonce = stored.nonce.toUByteArray(),
                key = sodiumKey
            ).let { opened ->
                opened.toByteArray().also { opened.fill(0U) }
            }
        } catch (_: Exception) {
            null
        } finally {
            sodiumKey.fill(0U)
        }
    }

    private inline fun <T> locked(block: () -> T): T {
        condition.lock()
        try {
            return block()
        } finally {
            condition.unlock()
        }
    }

    // The system generator: the database driver creates keys outside a coroutine, where libsodium can't be initialized.
    private fun randomBytes(size: Int): ByteArray {
        val bytes = ByteArray(size)
        val status = bytes.usePinned { pinned -> SecRandomCopyBytes(kSecRandomDefault, size.toULong(), pinned.addressOf(0)) }
        check(status == errSecSuccess) { "The system random generator failed ($status)" }
        return bytes
    }

    private fun ByteArray.toUByteArray(): UByteArray = UByteArray(size) { index -> this[index].toUByte() }

    private fun UByteArray.toByteArray(): ByteArray = ByteArray(size) { index -> this[index].toByte() }

    private sealed interface StoredKey {
        class Plain(
            val key: ByteArray
        ) : StoredKey

        class Bound(
            val salt: ByteArray,
            val nonce: ByteArray,
            val encryptedKey: ByteArray
        ) : StoredKey
    }

    private companion object {
        const val KEYCHAIN_SERVICE = "com.cbgm.sparrow.database.key.v1"
        const val KEYCHAIN_ACCOUNT = "database-key"
        const val TYPE_PLAIN: Byte = 0
        const val TYPE_BOUND: Byte = 1
        const val KEY_SIZE = 32
        const val SALT_SIZE = 16
        const val NONCE_SIZE = 24
        const val TAG_SIZE = 16
        const val PLAIN_SIZE = 1 + KEY_SIZE
        const val BOUND_SIZE = 1 + SALT_SIZE + NONCE_SIZE + KEY_SIZE + TAG_SIZE
        val PATTERN_ASSOCIATED_DATA = "sparrow.database.key.pattern.v1".encodeToByteArray()
        val FILE_KEY_LABEL = "sparrow.files.v1".encodeToByteArray()
    }
}
