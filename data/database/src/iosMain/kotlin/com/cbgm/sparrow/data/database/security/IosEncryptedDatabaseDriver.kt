package com.cbgm.sparrow.data.database.security

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.NativeSQLiteDriver
import androidx.sqlite.execSQL
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.core.util.logging.SparrowLog
import platform.Foundation.NSFileManager
import platform.Foundation.NSLock
import kotlin.concurrent.Volatile

/**
 * Opens the database with SQLCipher (AES-256, every page encrypted) under the key from [keyStorage], like
 * EncryptedDatabaseDriver on Android. SQLCipher is linked into the iOS app; the framework driver only talks to the
 * SQLite the app links. Every connection checks that this really is SQLCipher and refuses to open otherwise, so a
 * build that accidentally links Apple's plain SQLite can never write an unencrypted database.
 *
 * The first open of a process puts a database restored from a backup in place, waits until the App Lock is unlocked
 * when the key is bound to the pattern, and starts over with an empty database when a database file is left whose key
 * is gone (the key was erased, or the app was reinstalled).
 */
internal class IosEncryptedDatabaseDriver(
    private val keyStorage: IosDatabaseKeyStorage
) : SQLiteDriver {
    private val logger = SparrowLog.withTag("EncryptedDatabase")
    private val delegate = NativeSQLiteDriver()
    private val lock = NSLock()

    @Volatile
    private var keyStatement: String? = null

    // Room keeps its own pool and opens every connection through open(), so each one gets the key.
    override val hasConnectionPool: Boolean = false

    override fun open(fileName: String): SQLiteConnection {
        val statement = keyStatementFor(fileName)
        val connection = delegate.open(fileName)
        try {
            connection.execSQL(statement)
            checkNotNull(connection.cipherVersion()) {
                "SQLCipher is not linked into the app; the database is not opened without encryption"
            }
            // Reading the schema fails here, not later, when the key does not fit the file.
            val schema = connection.prepare("SELECT count(*) FROM sqlite_master")
            try {
                schema.step()
            } finally {
                schema.close()
            }
            return connection
        } catch (failure: Throwable) {
            connection.close()
            throw failure
        }
    }

    private fun keyStatementFor(fileName: String): String {
        keyStatement?.let { return it }
        lock.lock()
        try {
            keyStatement?.let { return it }
            swapInRestored(fileName)
            val key = keyStorage.awaitKey() ?: run {
                if (databaseFilesOf(fileName).any { path -> NSFileManager.defaultManager.fileExistsAtPath(path) }) {
                    logger.error { "The database key is gone; the unreadable encrypted database is replaced by an empty one" }
                    deleteDatabaseFiles(fileName)
                }
                logger.info { "Creating a new database key" }
                keyStorage.createKey()
            }
            // SQLCipher's raw key form: the key is used directly, without the slow passphrase derivation.
            val statement = "PRAGMA key = \"x'${key.toHexString()}'\""
            key.fill(0)
            keyStatement = statement
            return statement
        } finally {
            lock.unlock()
        }
    }

    /**
     * Puts the database IosLocalDataSnapshot prepared from a backup in place of the current one. Deleting first and moving
     * second is safe to repeat: after a crash in between, the next start finds only the restored file and finishes.
     */
    private fun swapInRestored(fileName: String) {
        val restored = fileName + RESTORED_DATABASE_SUFFIX
        if (!NSFileManager.defaultManager.fileExistsAtPath(restored)) return
        logger.info { "Putting the database restored from a backup in place" }
        deleteDatabaseFiles(fileName)
        check(NSFileManager.defaultManager.moveItemAtPath(restored, toPath = fileName, error = null)) {
            "Could not move the restored database into place"
        }
    }

    private fun deleteDatabaseFiles(fileName: String) {
        databaseFilesOf(fileName)
            .filter { path -> NSFileManager.defaultManager.fileExistsAtPath(path) }
            .forEach { path ->
                check(NSFileManager.defaultManager.removeItemAtPath(path, error = null)) { "Could not delete $path" }
            }
    }

    private fun databaseFilesOf(fileName: String): List<String> =
        listOf(fileName, "$fileName-wal", "$fileName-shm", "$fileName-journal")

    /** SQLCipher's version, or null when the linked SQLite is not SQLCipher. */
    private fun SQLiteConnection.cipherVersion(): String? {
        val statement = prepare("PRAGMA cipher_version")
        try {
            return if (statement.step()) statement.getText(0).takeIf(String::isNotBlank) else null
        } finally {
            statement.close()
        }
    }
}

/** A database from a backup, waiting beside the database file to replace it at the next start. */
internal const val RESTORED_DATABASE_SUFFIX = ".restored"
