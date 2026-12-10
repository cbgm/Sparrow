package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import okio.Sink
import okio.Source

/** Backups are not available on iOS yet. */
internal class IosBackupDocumentDataSource : BackupDocumentDataSource {
    override fun openSink(destination: String): Sink =
        throw UnsupportedOperationException("Backups are not available on iOS yet")

    override fun openSource(document: String): Source =
        throw UnsupportedOperationException("Backups are not available on iOS yet")

    override fun size(document: String): Long? = null

    override fun delete(destination: String) = Unit
}
