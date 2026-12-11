package com.cbgm.sparrow.data.database.backup

import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.Source

/** Backups are not available on iOS yet. */
class IosLocalDataSnapshot : LocalDataSnapshot {
    override val temporaryDirectory: Path = "/tmp".toPath()

    override suspend fun exportDatabase(target: Path, includeMessages: Boolean, includeAttachments: Boolean): DatabaseExport =
        unsupported()

    override suspend fun conversationCount(): Int = 0

    override suspend fun storedFiles(includeAttachments: Boolean): List<StoredFile> = unsupported()

    override fun openStoredFile(relativePath: String): Source = unsupported()

    override suspend fun attachmentBytes(): Long = 0L

    override suspend fun prepareDatabaseRestore(copy: Path, key: ByteArray) = unsupported()

    override fun restoreStoredFile(relativePath: String): Sink = unsupported()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Backups are not available on iOS yet")
}
