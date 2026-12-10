package com.cbgm.sparrow.data.database.backup

import okio.Path
import okio.Sink
import okio.Source

/** A copy of what Sparrow stores on this device, for a backup: the database and the files beside it. */
interface LocalDataSnapshot {
    /**
     * Copies the database into [target], encrypted with a new random key that is returned (raw SQLCipher key).
     * Contacts, groups, conversations and their keys are always in it. Without [includeMessages] the conversations are
     * empty. Without [includeAttachments] the copy forgets the local attachment files, so they are downloaded again
     * where the network still has them.
     */
    suspend fun exportDatabase(target: Path, includeMessages: Boolean, includeAttachments: Boolean): DatabaseExport

    /** How many conversations there are, for the backup screen. */
    suspend fun conversationCount(): Int

    /** The stored files to back up, by path relative to Sparrow's private file directory. */
    suspend fun storedFiles(includeAttachments: Boolean): List<StoredFile>

    /** One of [storedFiles], decrypted. */
    fun openStoredFile(relativePath: String): Source

    /** Bytes the locally stored attachments take, decrypted. */
    suspend fun attachmentBytes(): Long

    /** A directory for temporary files that is cleared by the platform when space runs out. */
    val temporaryDirectory: Path

    /**
     * Prepares the database copy at [copy] (encrypted with [key], made by [exportDatabase]) to replace this device's
     * database at the next app start, before anything opens it. The copy is re-encrypted with this device's key.
     */
    suspend fun prepareDatabaseRestore(copy: Path, key: ByteArray)

    /** Writes a stored file of a backup back; only paths that [storedFiles] can list are accepted. */
    fun restoreStoredFile(relativePath: String): Sink
}

class DatabaseExport(
    val schemaVersion: Int,
    val key: ByteArray
)

data class StoredFile(
    val relativePath: String,
    val byteSize: Long
)
