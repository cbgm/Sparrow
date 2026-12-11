package com.cbgm.sparrow.feature.backup.device

import android.content.Context
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import okio.Sink
import okio.Source
import okio.sink
import okio.source

/**
 * Writes to and reads from the document Android's file picker created or opened; Sparrow needs no storage permission
 * for it.
 */
internal class AndroidBackupDocumentDataSource(
    private val context: Context
) : BackupDocumentDataSource {
    override fun openSink(destination: String): Sink =
        checkNotNull(context.contentResolver.openOutputStream(destination.toUri(), "wt")) {
            "Cannot open the selected backup destination"
        }.sink()

    override fun openSource(document: String): Source =
        checkNotNull(context.contentResolver.openInputStream(document.toUri())) {
            "Cannot open the selected backup"
        }.source()

    override fun size(document: String): Long? =
        context.contentResolver.query(document.toUri(), arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (column >= 0 && cursor.moveToFirst() && !cursor.isNull(column)) cursor.getLong(column) else null
        }

    override fun delete(destination: String) {
        DocumentsContract.deleteDocument(context.contentResolver, destination.toUri())
    }
}
