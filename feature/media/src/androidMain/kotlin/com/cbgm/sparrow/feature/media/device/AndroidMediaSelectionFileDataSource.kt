package com.cbgm.sparrow.feature.media.device

import android.content.Context
import com.cbgm.sparrow.feature.media.data.datasource.MediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.data.model.StoredMediaSelectionPathsDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.File

/** Copies of picked media, written through the app's [fileSystem], so they are stored encrypted. */
internal class AndroidMediaSelectionFileDataSource(
    private val context: Context,
    private val fileSystem: FileSystem
) : MediaSelectionFileDataSource {
    private val directory: File get() = File(context.filesDir, "pending-media")

    override suspend fun save(id: String, bytes: ByteArray, previewBytes: ByteArray?): StoredMediaSelectionPathsDto =
        withContext(Dispatchers.IO) {
            require(bytes.isNotEmpty()) { "Selected media cannot be empty" }
            val safeId = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            require(safeId.isNotEmpty()) { "Invalid media ID" }
            val folder = directory.apply { check(isDirectory || mkdirs()) { "Cannot create media storage" } }
            val original = File(folder, "$safeId.content")
            val preview = previewBytes?.let { File(folder, "$safeId.preview") }
            try {
                write(original.toOkioPath(), bytes)
                if (preview != null) write(preview.toOkioPath(), previewBytes)
            } catch (error: Exception) {
                original.delete()
                preview?.delete()
                throw error
            }
            StoredMediaSelectionPathsDto(original.absolutePath, preview?.absolutePath)
        }

    override suspend fun read(localFilePath: String): ByteArray = withContext(Dispatchers.IO) {
        val file = requirePrivateFile(localFilePath)
        require(file.isFile) { "Selected media is no longer available" }
        fileSystem.read(file.toOkioPath()) { readByteArray() }
    }

    override suspend fun delete(localFilePath: String) = withContext(Dispatchers.IO) {
        val file = requirePrivateFile(localFilePath)
        if (file.exists()) check(file.delete()) { "Could not delete temporary media" }
    }

    override suspend fun exists(localFilePath: String): Boolean = withContext(Dispatchers.IO) {
        requirePrivateFile(localFilePath).isFile
    }

    override suspend fun deleteStale(keepPaths: Set<String>): Unit = withContext(Dispatchers.IO) {
        val keep = keepPaths.mapTo(mutableSetOf()) { File(it).canonicalPath }
        val expiry = System.currentTimeMillis() - STALE_FILE_AGE_MS
        directory.listFiles()?.forEach { old ->
            if (old.isFile && old.lastModified() in 1L until expiry && old.canonicalPath !in keep &&
                (old.name.endsWith(".content") || old.name.endsWith(".preview"))
            ) {
                old.delete() // Best effort: one file that cannot be deleted must not stop the others.
            }
        }
    }

    private fun write(path: Path, bytes: ByteArray) {
        fileSystem.write(path) { write(bytes) }
    }

    private companion object {
        // Copies left after a process kill. Kept files (drafts) never count; the window spares files a screen still uses.
        const val STALE_FILE_AGE_MS = 7L * 24 * 60 * 60 * 1_000
    }

    private fun requirePrivateFile(path: String): File {
        val folder = directory.canonicalFile
        val file = File(path).canonicalFile
        require(file.parentFile == folder) { "Invalid selected media path" }
        return file
    }
}
