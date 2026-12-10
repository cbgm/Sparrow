package com.cbgm.sparrow.core.crypto.backup

import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.buffer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class SodiumBackupArchiveCipherTest {
    private val cipher = SodiumBackupArchiveCipher()
    private val password = "correct horse battery".toCharArray()

    private suspend fun encrypt(plaintext: ByteArray): Buffer {
        val file = Buffer()
        cipher.encryptingSink(file, password).buffer().use { sink -> sink.write(plaintext) }
        return file
    }

    @Test
    fun roundTripsDataLargerThanOneFrame() =
        runTest {
            val plaintext = Random(1).nextBytes(200_000)
            val file = encrypt(plaintext)
            val decrypted = cipher.decryptingSource(file, password).buffer().use { it.readByteArray() }
            assertContentEquals(plaintext, decrypted)
        }

    @Test
    fun roundTripsAnEmptyStream() =
        runTest {
            val file = encrypt(ByteArray(0))
            val decrypted = cipher.decryptingSource(file, password).buffer().use { it.readByteArray() }
            assertContentEquals(ByteArray(0), decrypted)
        }

    @Test
    fun wrongPasswordIsReportedAsSuch() =
        runTest {
            val file = encrypt(ByteArray(10) { 7 })
            assertFailsWith<BackupPasswordException> {
                cipher.decryptingSource(file, "wrong password!!".toCharArray()).buffer().use { it.readByteArray() }
            }
        }

    @Test
    fun cutOffFileIsDetected() =
        runTest {
            val file = encrypt(Random(2).nextBytes(150_000))
            val cut = Buffer().apply { write(file.readByteArray(file.size - 70_000)) }
            assertFailsWith<BackupCorruptedException> {
                cipher.decryptingSource(cut, password).buffer().use { it.readByteArray() }
            }
        }

    @Test
    fun shortPasswordIsRefused() =
        runTest {
            assertFailsWith<IllegalArgumentException> { cipher.encryptingSink(Buffer(), "short".toCharArray()) }
        }
}
