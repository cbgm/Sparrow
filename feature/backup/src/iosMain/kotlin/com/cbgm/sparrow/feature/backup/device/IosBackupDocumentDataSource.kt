package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import okio.Buffer
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.Source
import okio.Timeout
import platform.Foundation.NSError
import platform.Foundation.NSFileCoordinator
import platform.Foundation.NSFileCoordinatorWritingForReplacing
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL

/**
 * Writes to and reads from the file a document picker gave: a backup in the folder BackupDocumentLauncher picked
 * (accessible for the rest of the process), the copy of a picked backup that OpenDocumentLauncher made, or a backup
 * for the share sheet in the app's temporary folder.
 *
 * A backup for a picked folder is written in the temporary folder first and copied there when it is complete, through
 * a file coordinator: iCloud Drive and other file providers only take a file that way, a direct write was lost.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class IosBackupDocumentDataSource : BackupDocumentDataSource {
    override fun openSink(destination: String): Sink {
        val target = requireNotNull(NSURL.URLWithString(destination)) { "Not the address of a file" }
        val path = pathOf(destination)
        if (path.toString().startsWith(temporaryFolder().toString())) return FileSystem.SYSTEM.sink(path)
        val staging = temporaryFolder() / STAGING_FOLDER
        FileSystem.SYSTEM.createDirectories(staging)
        val file = staging / path.name
        val staged = FileSystem.SYSTEM.sink(file)
        // okio's ForwardingSink exists only on the JVM.
        return object : Sink {
            override fun write(source: Buffer, byteCount: Long) = staged.write(source, byteCount)

            override fun flush() = staged.flush()

            override fun timeout(): Timeout = staged.timeout()

            override fun close() {
                try {
                    staged.close()
                    copyCoordinated(file, target)
                } finally {
                    FileSystem.SYSTEM.delete(file, mustExist = false)
                }
            }
        }
    }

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

    private fun temporaryFolder(): Path = NSTemporaryDirectory().toPath()

    /** Puts [file] at [target], replacing an older file there, the way file providers expect. */
    private fun copyCoordinated(file: Path, target: NSURL) {
        val source = NSURL.fileURLWithPath(file.toString())
        memScoped {
            val coordinationError = alloc<ObjCObjectVar<NSError?>>()
            var copyFailure: String? = null
            NSFileCoordinator(filePresenter = null).coordinateWritingItemAtURL(
                url = target,
                options = NSFileCoordinatorWritingForReplacing,
                error = coordinationError.ptr
            ) { writable ->
                val destination = writable ?: target
                val manager = NSFileManager.defaultManager
                manager.removeItemAtURL(destination, error = null)
                memScoped {
                    val copyError = alloc<ObjCObjectVar<NSError?>>()
                    if (!manager.copyItemAtURL(source, toURL = destination, error = copyError.ptr)) {
                        copyFailure = copyError.value?.localizedDescription ?: "The backup could not be copied"
                    }
                }
            }
            coordinationError.value?.let { error -> throw IOException(error.localizedDescription) }
            copyFailure?.let { message -> throw IOException(message) }
        }
    }

    private companion object {
        const val SHARE_FOLDER = "backup-share"

        // A backup is written here before it is copied into the picked folder.
        const val STAGING_FOLDER = "backup-staging"
    }
}
