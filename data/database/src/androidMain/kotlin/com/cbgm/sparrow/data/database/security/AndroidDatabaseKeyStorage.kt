package com.cbgm.sparrow.data.database.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import java.util.concurrent.locks.ReentrantLock
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.withLock

/**
 * Keeps the random database key on disk only wrapped (AES-256-GCM) by a key that never leaves the Android Keystore.
 * While the key is bound to the App Lock pattern, the wrapped content is itself the key encrypted with the pattern
 * key (AES-256-GCM): the database then opens only after [unlock], and [awaitKey] waits for it.
 *
 * Content inside the Keystore layer: `0x00 key` (not bound) or `0x01 salt iv encryptedKey` (bound to a pattern).
 */
internal class AndroidDatabaseKeyStorage(
    private val wrappedKeyFile: File
) : DatabaseKeyProtection {
    private val lock = ReentrantLock()
    private val unlocked = lock.newCondition()
    private var key: ByteArray? = null

    /**
     * The database key. Returns at once when it is not bound to a pattern, waits for [unlock] when it is, and returns
     * null when there is none or it can no longer be unwrapped.
     */
    fun awaitKey(): ByteArray? =
        lock.withLock {
            while (key == null) {
                when (val stored = readStored()) {
                    null -> return null
                    is StoredKey.Plain -> key = stored.key
                    is StoredKey.Bound -> unlocked.await()
                }
            }
            key?.copyOf()
        }

    /** The key for Sparrow's private files, derived from the database key; waits like [awaitKey]. */
    fun awaitFileKey(): ByteArray {
        val databaseKey = checkNotNull(awaitKey()) { "The database key is not available" }
        return try {
            Mac.getInstance(HMAC).run {
                init(SecretKeySpec(databaseKey, HMAC))
                doFinal(FILE_KEY_LABEL)
            }
        } finally {
            databaseKey.fill(0)
        }
    }

    /** Creates a new random database key, replacing any old one, and stores it protected by the Keystore only. */
    fun createKey(): ByteArray =
        lock.withLock {
            deleteWrappingKey()
            val newKey = randomBytes(KEY_SIZE)
            write(byteArrayOf(TYPE_PLAIN) + newKey)
            key = newKey
            newKey.copyOf()
        }

    override suspend fun patternKeySalt(): ByteArray? =
        withContext(Dispatchers.IO) {
            lock.withLock { (readStored() as? StoredKey.Bound)?.salt }
        }

    override suspend fun isUnlocked(): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock { key != null || readStored() !is StoredKey.Bound }
        }

    override suspend fun unlock(patternKey: ByteArray): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (key != null) return@withLock true
                val stored = readStored() as? StoredKey.Bound ?: return@withLock false
                val opened = try {
                    Cipher.getInstance(TRANSFORMATION).run {
                        init(Cipher.DECRYPT_MODE, SecretKeySpec(patternKey, AES), GCMParameterSpec(TAG_BITS, stored.iv))
                        updateAAD(PATTERN_ASSOCIATED_DATA)
                        doFinal(stored.encryptedKey)
                    }
                } catch (_: GeneralSecurityException) {
                    return@withLock false
                }
                key = opened
                unlocked.signalAll()
                true
            }
        }

    override suspend fun bindToPattern(patternKey: ByteArray, salt: ByteArray) {
        withContext(Dispatchers.IO) {
            lock.withLock {
                val current = keyInMemory()
                val iv = randomBytes(IV_SIZE)
                val encryptedKey = Cipher.getInstance(TRANSFORMATION).run {
                    init(Cipher.ENCRYPT_MODE, SecretKeySpec(patternKey, AES), GCMParameterSpec(TAG_BITS, iv))
                    updateAAD(PATTERN_ASSOCIATED_DATA)
                    doFinal(current)
                }
                write(byteArrayOf(TYPE_BOUND) + salt + iv + encryptedKey)
            }
        }
    }

    override suspend fun unbindFromPattern() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (readStored() !is StoredKey.Bound) return@withLock
                write(byteArrayOf(TYPE_PLAIN) + keyInMemory())
            }
        }
    }

    override suspend fun erase() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                key?.fill(0)
                key = null
                deleteWrappingKey()
                wrappedKeyFile.delete()
            }
        }
    }

    /** The key for rewrapping: the unlocked one, or a new one when none exists yet. */
    private fun keyInMemory(): ByteArray {
        key?.let { return it }
        return when (val stored = readStored()) {
            null -> createKey()
            is StoredKey.Plain -> stored.key.also { key = it }
            is StoredKey.Bound -> error("The database key is still locked")
        }
    }

    private fun readStored(): StoredKey? {
        val wrappingKey = existingWrappingKey() ?: return null
        if (!wrappedKeyFile.isFile) return null
        val wrapped = wrappedKeyFile.readBytes()
        if (wrapped.size <= IV_SIZE + TAG_SIZE) return null

        val content = try {
            Cipher.getInstance(TRANSFORMATION).run {
                init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(TAG_BITS, wrapped, 0, IV_SIZE))
                updateAAD(KEYSTORE_ASSOCIATED_DATA)
                doFinal(wrapped, IV_SIZE, wrapped.size - IV_SIZE)
            }
        } catch (_: GeneralSecurityException) {
            return null
        }
        return when {
            content.size == PLAIN_SIZE && content[0] == TYPE_PLAIN -> StoredKey.Plain(content.copyOfRange(1, PLAIN_SIZE))
            content.size == BOUND_SIZE && content[0] == TYPE_BOUND -> StoredKey.Bound(
                salt = content.copyOfRange(1, 1 + SALT_SIZE),
                iv = content.copyOfRange(1 + SALT_SIZE, 1 + SALT_SIZE + IV_SIZE),
                encryptedKey = content.copyOfRange(1 + SALT_SIZE + IV_SIZE, BOUND_SIZE)
            )
            else -> null
        }.also { content.fill(0) }
    }

    private fun write(content: ByteArray) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, existingWrappingKey() ?: generateWrappingKey())
            updateAAD(KEYSTORE_ASSOCIATED_DATA)
        }
        val ciphertext = try {
            cipher.doFinal(content)
        } finally {
            content.fill(0)
        }
        check(cipher.iv.size == IV_SIZE) { "Android Keystore returned an invalid AES-GCM IV" }

        wrappedKeyFile.parentFile?.mkdirs()
        val temporaryFile = File(wrappedKeyFile.path + TEMPORARY_SUFFIX)
        temporaryFile.outputStream().use { output ->
            output.write(cipher.iv)
            output.write(ciphertext)
            output.fd.sync()
        }
        check(temporaryFile.renameTo(wrappedKeyFile)) { "Could not store the database key" }
    }

    private fun existingWrappingKey(): SecretKey? = keyStore().getKey(KEY_ALIAS, null) as? SecretKey

    private fun deleteWrappingKey() {
        keyStore().deleteEntry(KEY_ALIAS)
    }

    private fun generateWrappingKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(KEY_SIZE * Byte.SIZE_BITS)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generateKey()
        }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also(SecureRandom()::nextBytes)

    private sealed interface StoredKey {
        class Plain(
            val key: ByteArray
        ) : StoredKey

        class Bound(
            val salt: ByteArray,
            val iv: ByteArray,
            val encryptedKey: ByteArray
        ) : StoredKey
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "com.cbgm.sparrow.database.key.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val AES = "AES"
        const val HMAC = "HmacSHA256"
        const val TEMPORARY_SUFFIX = ".tmp"
        const val TYPE_PLAIN: Byte = 0
        const val TYPE_BOUND: Byte = 1
        const val KEY_SIZE = 32
        const val SALT_SIZE = 16
        const val IV_SIZE = 12
        const val TAG_SIZE = 16
        const val TAG_BITS = TAG_SIZE * 8
        const val PLAIN_SIZE = 1 + KEY_SIZE
        const val BOUND_SIZE = 1 + SALT_SIZE + IV_SIZE + KEY_SIZE + TAG_SIZE
        val KEYSTORE_ASSOCIATED_DATA = "sparrow.database.key.v1".encodeToByteArray()
        val FILE_KEY_LABEL = "sparrow.files.v1".encodeToByteArray()
        val PATTERN_ASSOCIATED_DATA = "sparrow.database.key.pattern.v1".encodeToByteArray()
    }
}
