package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.Source
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL

/**
 * Writes to and reads from the file a document picker gave: a backup in the folder BackupDocumentLauncher picked
 * (accessible for the rest of the process), the copy of a picked backup that OpenDocumentLauncher made, or a backup
 * for the share sheet in the app's temporary folder.
 */
internal class IosBackupDocumentDataSource : BackupDocumentDataSource {
    override fun openSink(destination: String): Sink = FileSystem.SYSTEM.sink(pathOf(destination))

    override fun openSource(document: String): Source = FileSystem.SYSTEM.source(pathOf(document))

    override fun size(document: String): Long? = FileSystem.SYSTEM.metadataOrNull(pathOf(document))?.size

    override fun delete(destination: String) = FileSystem.SYSTEM.delete(pathOf(destination), mustExist = false)

    override fun shareDestination(fileName: String): String {
        val folder = NSTemporaryDirectory().toPath() / SHARE_FOLDER
        FileSystem.SYSTEM.deleteRecursively(folder, mustExist = false)
        FileSystem.SYSTEM.createDirectories(folder)
        return NSURL.fileURLWithPath((folder / fileName).toString()).absoluteString
            ?: error("Cannot address the shared backup")
    }

    private fun pathOf(document: String): Path =
        requireNotNull(NSURL.URLWithString(document)?.path) { "Not the address of a file" }.toPath()

    private companion object {
        const val SHARE_FOLDER = "backup-share"
    }
}
