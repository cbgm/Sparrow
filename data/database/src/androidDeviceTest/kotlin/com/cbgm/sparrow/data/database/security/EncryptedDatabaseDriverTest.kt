package com.cbgm.sparrow.data.database.security

import android.content.Context
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Requires an Android device: uses SQLCipher's native library and the Android Keystore. */
class EncryptedDatabaseDriverTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val databaseFile = context.getDatabasePath("encryption-test.db")
    private val keyFile = File(context.noBackupFilesDir, "encryption-test.db.key")
    private val keyStorage = AndroidDatabaseKeyStorage(keyFile)

    @BeforeTest
    fun setup() = runBlocking<Unit> {
        keyStorage.erase()
        DatabaseFiles(databaseFile).deleteAll()
        databaseFile.parentFile?.mkdirs()
    }

    @AfterTest
    fun tearDown() = runBlocking<Unit> {
        keyStorage.erase()
        DatabaseFiles(databaseFile).deleteAll()
    }

    @Test
    fun encryptsExistingPlaintextDatabaseAndKeepsItsContent() {
        BundledSQLiteDriver().open(databaseFile.path).useConnection { connection ->
            connection.execSQL("PRAGMA journal_mode = WAL")
            connection.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY, text TEXT NOT NULL)")
            connection.execSQL("INSERT INTO messages (text) VALUES ('hello'), ('secret')")
            connection.execSQL("PRAGMA user_version = 65")
        }
        assertTrue(DatabaseFiles(databaseFile).isPlaintext())

        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            assertEquals(65L, connection.longQuery("PRAGMA user_version"))
            assertEquals(2L, connection.longQuery("SELECT count(*) FROM messages"))
        }

        val files = DatabaseFiles(databaseFile)
        assertTrue(files.isEncrypted())
        assertFalse(files.plaintextBackup.exists())
        assertFalse(files.encrypting.exists())
        assertFalse(databaseFile.readBytes().decodeToString(throwOnInvalidSequence = false).contains("secret"))
    }

    @Test
    fun reopensWithStoredKeyAndPlainSqliteCannotRead() {
        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            connection.execSQL("CREATE TABLE notes (text TEXT)")
            connection.execSQL("INSERT INTO notes VALUES ('kept')")
        }

        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            assertEquals(1L, connection.longQuery("SELECT count(*) FROM notes"))
        }
        assertFailsWith<Exception> {
            BundledSQLiteDriver().open(databaseFile.path).useConnection { it.longQuery("SELECT count(*) FROM notes") }
        }
    }

    @Test
    fun erasedKeyStartsOverWithEmptyDatabase() = runBlocking<Unit> {
        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            connection.execSQL("CREATE TABLE notes (text TEXT)")
        }

        keyStorage.erase()

        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            assertEquals(0L, connection.longQuery("SELECT count(*) FROM sqlite_master WHERE name = 'notes'"))
        }
    }

    @Test
    fun keyBoundToPatternWaitsForUnlockAfterRestart() = runBlocking<Unit> {
        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            connection.execSQL("CREATE TABLE notes (text TEXT)")
            connection.execSQL("INSERT INTO notes VALUES ('kept')")
        }
        val patternKey = ByteArray(32) { 7 }
        keyStorage.bindToPattern(patternKey, ByteArray(16) { 1 })

        val restarted = AndroidDatabaseKeyStorage(keyFile)
        assertFalse(restarted.isUnlocked())
        assertFalse(restarted.unlock(ByteArray(32) { 8 }))
        val count = CompletableFuture.supplyAsync {
            EncryptedDatabaseDriver(restarted).open(databaseFile.path).useConnection { connection ->
                connection.longQuery("SELECT count(*) FROM notes")
            }
        }
        Thread.sleep(500)
        assertFalse(count.isDone)

        assertTrue(restarted.unlock(patternKey))
        assertEquals(1L, count.get(10, TimeUnit.SECONDS))
    }

    @Test
    fun unbindingOpensWithoutPatternAgain() = runBlocking<Unit> {
        EncryptedDatabaseDriver(keyStorage).open(databaseFile.path).useConnection { connection ->
            connection.execSQL("CREATE TABLE notes (text TEXT)")
        }
        keyStorage.bindToPattern(ByteArray(32) { 7 }, ByteArray(16) { 1 })
        keyStorage.unbindFromPattern()

        val restarted = AndroidDatabaseKeyStorage(keyFile)
        assertTrue(restarted.isUnlocked())
        EncryptedDatabaseDriver(restarted).open(databaseFile.path).useConnection { connection ->
            assertEquals(1L, connection.longQuery("SELECT count(*) FROM sqlite_master WHERE name = 'notes'"))
        }
    }

    private fun SQLiteConnection.longQuery(sql: String): Long = prepare(sql).use { statement ->
        statement.step()
        statement.getLong(0)
    }

    private inline fun <T> SQLiteConnection.useConnection(block: (SQLiteConnection) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }
}
