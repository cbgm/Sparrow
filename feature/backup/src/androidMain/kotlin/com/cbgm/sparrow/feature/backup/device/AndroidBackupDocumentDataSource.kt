package com.cbgm.sparrow.feature.backup.device

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import okio.Sink
import okio.Source
import okio.sink
import okio.source
import java.io.File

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
        val uri = destination.toUri()
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            uri.path?.let(::File)?.delete()
        } else {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        }
    }

    // A file address: the content resolver writes it directly, and BackupFileProvider shares it.
    override fun shareDestination(fileName: String): String {
        val folder = File(context.cacheDir, SHARE_FOLDER)
        folder.deleteRecursively()
        check(folder.mkdirs()) { "Cannot create the folder for shared backups" }
        return Uri.fromFile(File(folder, fileName)).toString()
    }

    private companion object {
        /** Also in res/xml/backup_file_paths.xml. */
        const val SHARE_FOLDER = "backup-share"
    }
}
