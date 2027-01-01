package com.cbgm.sparrow.feature.media.device

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.feature.media.data.datasource.MediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.data.model.StoredMediaSelectionPathsDto
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSinceNow

/** Selected media waiting to be sent, written and read through [fileSystem], which stores them encrypted. */
@OptIn(ExperimentalForeignApi::class)
internal class IosMediaSelectionFileDataSource(
    private val fileSystem: FileSystem
) : MediaSelectionFileDataSource {
    private val manager get() = NSFileManager.defaultManager

    // Application Support, not the temporary directory: drafts keep their attachments here across app starts.
    private val folder: NSURL
        get() {
            val support = manager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
            return requireNotNull(support.URLByAppendingPathComponent("sparrow-pending-media"))
        }

    private val folderPath: Path get() = requireNotNull(folder.path).toPath()

    override suspend fun save(id: String, bytes: ByteArray, previewBytes: ByteArray?): StoredMediaSelectionPathsDto =
        withContext(ioDispatcher) {
            require(bytes.isNotEmpty()) { "Selected media cannot be empty" }
            val safeId = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            require(safeId.isNotEmpty()) { "Invalid media ID" }
            fileSystem.createDirectories(folderPath)
            val original = folderPath / "$safeId.content"
            val preview = previewBytes?.let { folderPath / "$safeId.preview" }
            try {
                fileSystem.write(original) { write(bytes) }
                if (preview != null) fileSystem.write(preview) { write(requireNotNull(previewBytes)) }
            } catch (error: Exception) {
                fileSystem.delete(original, mustExist = false)
                preview?.let { path -> fileSystem.delete(path, mustExist = false) }
                throw error
            }
            StoredMediaSelectionPathsDto(original.toString(), preview?.toString())
        }

    override suspend fun read(localFilePath: String): ByteArray = withContext(ioDispatcher) {
        fileSystem.read(validate(localFilePath)) { readByteArray() }
    }

    override suspend fun delete(localFilePath: String) = withContext(ioDispatcher) {
        fileSystem.delete(validate(localFilePath), mustExist = false)
    }

    override suspend fun exists(localFilePath: String): Boolean = withContext(ioDispatcher) {
        fileSystem.exists(validate(localFilePath))
    }

    override suspend fun deleteStale(keepPaths: Set<String>): Unit = withContext(ioDispatcher) {
        val folderPath = requireNotNull(folder.path)
        manager.contentsOfDirectoryAtPath(folderPath, error = null)
            ?.mapNotNull { name -> name as? String }
            ?.filter { it.endsWith(".content") || it.endsWith(".preview") }
            ?.forEach { name ->
                val oldPath = "$folderPath/$name"
                val modified = manager.attributesOfItemAtPath(oldPath, error = null)
                    ?.get(NSFileModificationDate) as? NSDate
                if (oldPath !in keepPaths && modified != null && modified.timeIntervalSinceNow < -STALE_FILE_AGE_SECONDS) {
                    manager.removeItemAtPath(oldPath, error = null)
                }
            }
    }

    private companion object {
        // Copies left after a process kill. Kept files (drafts) never count; the window spares files a screen still uses.
        const val STALE_FILE_AGE_SECONDS = 7.0 * 24 * 60 * 60
    }

    private fun validate(path: String): Path {
        val prefix = requireNotNull(folder.path).trimEnd('/') + "/"
        require(path.startsWith(prefix) && !path.removePrefix(prefix).contains('/')) { "Invalid selected media path" }
        return path.toPath()
    }
}
