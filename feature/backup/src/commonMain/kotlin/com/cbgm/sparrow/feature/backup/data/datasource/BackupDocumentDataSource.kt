package com.cbgm.sparrow.feature.backup.data.datasource

import okio.Sink
import okio.Source

/** The document the user picked for a backup or a restore, by the address the system file picker returned. */
internal interface BackupDocumentDataSource {
    fun openSink(destination: String): Sink

    fun openSource(document: String): Source

    /** The document's size in bytes, or null when the system does not tell. */
    fun size(document: String): Long?

    /** Removes a document that was left incomplete. */
    fun delete(destination: String)

    /**
     * The address of a new file [fileName] in Sparrow's own folder for backups that are shared instead of saved. Shared
     * backups from before are removed: a receiving app may read its file a while after the share sheet closed.
     */
    fun shareDestination(fileName: String): String
}
