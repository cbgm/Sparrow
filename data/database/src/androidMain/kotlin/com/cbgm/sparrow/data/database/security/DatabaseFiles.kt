package com.cbgm.sparrow.data.database.security

import java.io.File
import java.io.RandomAccessFile

/**
 * The database file, its SQLite side files and the files used while an old plaintext database is encrypted.
 *
 * Encrypting swaps the files in two renames: database → [plaintextBackup], then [encrypting] → database. If the app
 * dies in between, [finishInterruptedSwap] completes or rolls back the swap at the next start.
 */
internal class DatabaseFiles(
    val database: File
) {
    val encrypting = File(database.path + ENCRYPTING_SUFFIX)
    val plaintextBackup = File(database.path + PLAINTEXT_BACKUP_SUFFIX)

    /** A database from a backup, waiting to replace [database] at the next start. */
    val restored = File(database.path + RESTORED_SUFFIX)

    /** True when the database is an ordinary, unencrypted SQLite file. */
    fun isPlaintext(): Boolean = database.isFile && hasPlaintextHeader(database)

    /** True when the database exists, is not empty and is not readable as plain SQLite. */
    fun isEncrypted(): Boolean = database.isFile && database.length() > 0 && !hasPlaintextHeader(database)

    fun finishInterruptedSwap() {
        if (!plaintextBackup.exists()) return

        if (!database.exists()) {
            val restored = if (encrypting.isFile) encrypting else plaintextBackup
            check(restored.renameTo(database)) { "Could not finish the database encryption" }
        }
        if (plaintextBackup.exists()) shred(plaintextBackup)
    }

    /**
     * Puts a restored database in place of the current one. Deleting first and renaming second is safe to repeat:
     * after a crash in between, the next start finds only [restored] and finishes.
     */
    fun swapInRestored() {
        if (!restored.isFile) return
        deleteSideFiles(database)
        database.delete()
        check(restored.renameTo(database)) { "Could not move the restored database into place" }
    }

    /** Moves the verified encrypted copy into place and destroys the plaintext file. */
    fun swapInEncrypted() {
        deleteSideFiles(database)
        check(database.renameTo(plaintextBackup)) { "Could not move the plaintext database aside" }
        check(encrypting.renameTo(database)) { "Could not move the encrypted database into place" }
        shred(plaintextBackup)
    }

    fun deleteEncryptingCopy() {
        encrypting.delete()
        deleteSideFiles(encrypting)
    }

    /** Deletes the database and everything belonging to it (used when its key is gone for good). */
    fun deleteAll() {
        database.delete()
        deleteSideFiles(database)
        deleteEncryptingCopy()
        plaintextBackup.delete()
    }

    private fun deleteSideFiles(file: File) {
        SIDE_FILE_SUFFIXES.forEach { suffix -> File(file.path + suffix).delete() }
    }

    /**
     * Overwrites the file with zeros before deleting it, so its plaintext does not simply stay in the freed blocks.
     * Flash storage may still keep old copies internally; only the encryption from now on protects reliably.
     */
    private fun shred(file: File) {
        RandomAccessFile(file, "rw").use { output ->
            val zeros = ByteArray(SHRED_CHUNK_SIZE)
            val length = output.length()
            while (output.filePointer < length) {
                output.write(zeros, 0, minOf(length - output.filePointer, zeros.size.toLong()).toInt())
            }
            output.fd.sync()
        }
        check(file.delete()) { "Could not delete ${file.name}" }
    }

    private fun hasPlaintextHeader(file: File): Boolean {
        if (file.length() < PLAINTEXT_HEADER.size) return false
        val header = ByteArray(PLAINTEXT_HEADER.size)
        RandomAccessFile(file, "r").use { input -> input.readFully(header) }
        return header.contentEquals(PLAINTEXT_HEADER)
    }

    private companion object {
        const val ENCRYPTING_SUFFIX = ".encrypting"
        const val PLAINTEXT_BACKUP_SUFFIX = ".plaintext"
        const val RESTORED_SUFFIX = ".restored"
        const val SHRED_CHUNK_SIZE = 64 * 1024
        val SIDE_FILE_SUFFIXES = listOf("-wal", "-shm", "-journal")
        val PLAINTEXT_HEADER = "SQLite format 3\u0000".encodeToByteArray()
    }
}
