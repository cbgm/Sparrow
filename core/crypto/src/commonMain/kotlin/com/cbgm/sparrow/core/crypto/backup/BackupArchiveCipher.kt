package com.cbgm.sparrow.core.crypto.backup

import okio.Sink
import okio.Source

/**
 * Password-protected streams for backup files, so even large backups are never held in memory as a whole.
 * Passwords need at least [MIN_PASSWORD_LENGTH] characters.
 */
interface BackupArchiveCipher {
    /** Everything written to the returned sink lands encrypted in [sink]; closing it seals the stream. */
    suspend fun encryptingSink(sink: Sink, password: CharArray): Sink

    /**
     * Decrypts what [encryptingSink] wrote. Throws [BackupPasswordException] when the password does not open the file,
     * [BackupCorruptedException] when the file was cut off or changed.
     */
    suspend fun decryptingSource(source: Source, password: CharArray): Source

    /** Whether [header] (the first bytes of a file) starts like a file [encryptingSink] wrote. */
    fun isArchive(header: ByteArray): Boolean

    companion object {
        const val MIN_PASSWORD_LENGTH = 12

        /** How many first bytes [isArchive] needs. */
        const val HEADER_BYTES = 8
    }
}

class BackupPasswordException : IllegalArgumentException("The password does not open this backup")

class BackupCorruptedException(
    message: String
) : IllegalStateException(message)
