package com.cbgm.sparrow.data.database.security

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.core.util.logging.SparrowLog
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.File

/**
 * Opens the database with SQLCipher (AES-256, every page encrypted) under the key from [keyStorage].
 *
 * The first open of a process prepares everything once, on Room's background thread:
 * - waits until the App Lock is unlocked when the key is bound to the pattern,
 * - finishes an encryption swap that was interrupted by a crash,
 * - starts over with an empty database when an encrypted file is left whose key is gone for good,
 * - encrypts an existing plaintext database from an older app version (copy, verify, swap, shred the old file),
 * - puts a database restored from a backup in place.
 */
internal class EncryptedDatabaseDriver(
    private val keyStorage: AndroidDatabaseKeyStorage
) : SQLiteDriver {
    private val logger = SparrowLog.withTag("EncryptedDatabase")
    private val lock = Any()

    @Volatile
    private var delegate: SQLiteDriver? = null

    override val hasConnectionPool: Boolean = true

    override fun open(fileName: String): SQLiteConnection = delegateFor(File(fileName)).open(fileName)

    private fun delegateFor(databaseFile: File): SQLiteDriver =
        delegate ?: synchronized(lock) {
            delegate ?: prepare(DatabaseFiles(databaseFile)).also { delegate = it }
        }

    private fun prepare(files: DatabaseFiles): SQLiteDriver {
        System.loadLibrary(SQLCIPHER_LIBRARY)
        files.finishInterruptedSwap()
        files.swapInRestored()

        logger.info { "Opening: plaintext=${files.isPlaintext()} encrypted=${files.isEncrypted()}" }
        val key = keyStorage.awaitKey() ?: run {
            if (files.isEncrypted()) {
                logger.error { "The database key is gone; the unreadable encrypted database is replaced by an empty one" }
                files.deleteAll()
            }
            logger.info { "Creating a new database key" }
            keyStorage.createKey()
        }
        val passphrase = rawKeyPassphrase(key)
        key.fill(0)

        if (files.isPlaintext()) encryptPlaintextDatabase(files, passphrase)
        return SQLCipherDriver(passphrase, null, null)
    }

    private fun encryptPlaintextDatabase(files: DatabaseFiles, passphrase: ByteArray) {
        files.deleteEncryptingCopy()

        val plaintext = SQLCipherDriver(ByteArray(0), null, null).open(files.database.path)
        val version = try {
            plaintext.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
            val version = plaintext.userVersion()
            plaintext.execSQL(
                "ATTACH DATABASE ${sqlString(files.encrypting.path)} AS encrypted KEY ${sqlString(passphrase.decodeToString())}"
            )
            plaintext.prepare("SELECT sqlcipher_export('encrypted')").use { it.step() }
            plaintext.execSQL("PRAGMA encrypted.user_version = $version")
            plaintext.execSQL("DETACH DATABASE encrypted")
            version
        } finally {
            plaintext.close()
        }

        val encrypted = SQLCipherDriver(passphrase, null, null).open(files.encrypting.path)
        try {
            check(encrypted.userVersion() == version && encrypted.tableCount() > 0L) {
                "The encrypted copy of the database does not match the original"
            }
        } finally {
            encrypted.close()
        }

        files.swapInEncrypted()
        logger.info { "Encrypted the plaintext database (schema $version)" }
    }

    private fun SQLiteConnection.userVersion(): Long = prepare("PRAGMA user_version").use { statement ->
        statement.step()
        statement.getLong(0)
    }

    private fun SQLiteConnection.tableCount(): Long =
        prepare("SELECT count(*) FROM sqlite_master WHERE type = 'table'").use { statement ->
            statement.step()
            statement.getLong(0)
        }

    private companion object {
        const val SQLCIPHER_LIBRARY = "sqlcipher"

        /** SQLCipher's raw key form: the key is used directly, without the slow passphrase derivation. */
        fun rawKeyPassphrase(key: ByteArray): ByteArray = "x'${key.toHexString()}'".encodeToByteArray()

        fun sqlString(value: String): String = "'" + value.replace("'", "''") + "'"
    }
}
