package com.cbgm.sparrow.data.database.security

import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EncryptedFileSystemTest {
    private val directory: Path = Files.createTempDirectory("encrypted-files").toFile().toOkioPath()
    private val plain = FileSystem.SYSTEM
    private val fileSystem = EncryptedFileSystem(plain) { ByteArray(32) { 5 } }

    @AfterTest
    fun tearDown() {
        plain.deleteRecursively(directory)
    }

    @Test
    fun roundTripsEverySizeAndHidesThePlaintext() {
        listOf(0, 1, CHUNK - 1, CHUNK, CHUNK + 1, 3 * CHUNK + 17).forEach { size ->
            val file = directory / "file-$size"
            val bytes = Random(size).nextBytes(size)
            fileSystem.write(file) { write(bytes) }

            assertTrue(fileSystem.isEncrypted(file))
            assertContentEquals(bytes, fileSystem.read(file) { readByteArray() })
            assertEquals(size.toLong(), fileSystem.metadata(file).size)
            if (size > 16) assertFalse(plain.read(file) { readByteArray() }.containsRun(bytes.copyOfRange(0, 16)))
        }
    }

    @Test
    fun readsAnyRangeThroughTheFileHandle() {
        val file = directory / "video"
        val bytes = Random(1).nextBytes(3 * CHUNK + 100)
        fileSystem.write(file) { write(bytes) }

        fileSystem.openReadOnly(file).use { handle ->
            assertEquals(bytes.size.toLong(), handle.size())
            listOf(0L, 5L, CHUNK - 3L, CHUNK.toLong(), 2L * CHUNK + 50).forEach { offset ->
                val buffer = ByteArray(10)
                val read = handle.read(offset, buffer, 0, buffer.size)
                assertContentEquals(bytes.copyOfRange(offset.toInt(), offset.toInt() + read), buffer.copyOfRange(0, read))
            }
            assertEquals(-1, handle.read(bytes.size.toLong(), ByteArray(4), 0, 4))
        }
    }

    @Test
    fun plainFilesAreReadAsTheyAre() {
        val file = directory / "old"
        plain.write(file) { writeUtf8("from an older version") }

        assertFalse(fileSystem.isEncrypted(file))
        assertEquals("from an older version", fileSystem.read(file) { readUtf8() })
    }

    @Test
    fun changedOrCutFilesFail() {
        val changed = directory / "changed"
        fileSystem.write(changed) { write(ByteArray(2 * CHUNK) { 1 }) }
        RandomAccessFile(changed.toFile(), "rw").use { file ->
            file.seek(40)
            file.write(file.read() xor 1)
        }
        assertFailsWith<IOException> { fileSystem.read(changed) { readByteArray() } }

        val cut = directory / "cut"
        fileSystem.write(cut) { write(ByteArray(2 * CHUNK) { 1 }) }
        RandomAccessFile(cut.toFile(), "rw").use { file -> file.setLength(21L + CHUNK + 16) }
        assertFailsWith<IOException> { fileSystem.read(cut) { readByteArray() } }
    }

    @Test
    fun appendingToAnEncryptedFileIsRefused() {
        val file = directory / "log"
        fileSystem.write(file) { writeUtf8("a") }

        assertFailsWith<IOException> { fileSystem.appendingSink(file) }
    }

    @Test
    fun existingPlainFilesAreConvertedAndLeftoversFinished() =
        runTest {
            val attachments = directory / "message-attachments"
            plain.createDirectories(attachments)
            plain.write(attachments / "a.bin") { writeUtf8("first") }
            plain.write(attachments / "b.bin") { writeUtf8("second") }
            // A run that stopped after moving the plain file aside and before moving the copy into place.
            plain.write(attachments / "c.bin.plaintext") { writeUtf8("third") }
            fileSystem.write(attachments / "c.bin.encrypting") { writeUtf8("third") }

            AndroidStoredFileEncryption(fileSystem, listOf(attachments, directory / "missing")).encryptExistingFiles()

            listOf("a.bin" to "first", "b.bin" to "second", "c.bin" to "third").forEach { (name, text) ->
                assertTrue(fileSystem.isEncrypted(attachments / name))
                assertEquals(text, fileSystem.read(attachments / name) { readUtf8() })
            }
            assertEquals(setOf("a.bin", "b.bin", "c.bin"), plain.list(attachments).map { it.name }.toSet())
        }

    private fun ByteArray.containsRun(run: ByteArray): Boolean =
        (0..size - run.size).any { start -> copyOfRange(start, start + run.size).contentEquals(run) }

    private companion object {
        const val CHUNK = 64 * 1024
    }
}
