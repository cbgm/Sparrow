package com.cbgm.sparrow.data.database.security

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseFilesTest {
    private val directory: File = Files.createTempDirectory("database-files").toFile()
    private val files = DatabaseFiles(File(directory, "sparrow.db"))

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun recognizesPlaintextAndEncryptedFiles() {
        assertFalse(files.isPlaintext())
        assertFalse(files.isEncrypted())

        files.database.writeBytes(PLAINTEXT)
        assertTrue(files.isPlaintext())
        assertFalse(files.isEncrypted())

        files.database.writeBytes(ENCRYPTED)
        assertFalse(files.isPlaintext())
        assertTrue(files.isEncrypted())

        files.database.writeBytes(ByteArray(0))
        assertFalse(files.isPlaintext())
        assertFalse(files.isEncrypted())
    }

    @Test
    fun swapReplacesPlaintextAndRemovesItsTraces() {
        files.database.writeBytes(PLAINTEXT)
        File(files.database.path + "-wal").writeBytes(PLAINTEXT)
        files.encrypting.writeBytes(ENCRYPTED)

        files.swapInEncrypted()

        assertContentEquals(ENCRYPTED, files.database.readBytes())
        assertFalse(files.encrypting.exists())
        assertFalse(files.plaintextBackup.exists())
        assertFalse(File(files.database.path + "-wal").exists())
    }

    @Test
    fun crashBetweenRenamesFinishesWithEncryptedCopy() {
        files.plaintextBackup.writeBytes(PLAINTEXT)
        files.encrypting.writeBytes(ENCRYPTED)

        files.finishInterruptedSwap()

        assertContentEquals(ENCRYPTED, files.database.readBytes())
        assertFalse(files.plaintextBackup.exists())
        assertFalse(files.encrypting.exists())
    }

    @Test
    fun crashWithoutEncryptedCopyRestoresPlaintext() {
        files.plaintextBackup.writeBytes(PLAINTEXT)

        files.finishInterruptedSwap()

        assertContentEquals(PLAINTEXT, files.database.readBytes())
        assertFalse(files.plaintextBackup.exists())
    }

    @Test
    fun crashBeforeShreddingRemovesLeftoverPlaintext() {
        files.database.writeBytes(ENCRYPTED)
        files.plaintextBackup.writeBytes(PLAINTEXT)

        files.finishInterruptedSwap()

        assertContentEquals(ENCRYPTED, files.database.readBytes())
        assertFalse(files.plaintextBackup.exists())
    }

    @Test
    fun deleteAllRemovesEveryFile() {
        files.database.writeBytes(ENCRYPTED)
        File(files.database.path + "-shm").writeBytes(ENCRYPTED)
        files.encrypting.writeBytes(ENCRYPTED)

        files.deleteAll()

        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    private companion object {
        val PLAINTEXT = "SQLite format 3\u0000".encodeToByteArray() + ByteArray(84)
        val ENCRYPTED = ByteArray(100) { (it * 7 + 3).toByte() }
    }
}
