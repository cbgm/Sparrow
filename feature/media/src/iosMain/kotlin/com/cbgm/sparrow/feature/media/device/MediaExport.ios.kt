package com.cbgm.sparrow.feature.media.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaExportItem
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.koin.compose.koinInject
import platform.Foundation.NSURL
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetChangeRequest
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
actual fun rememberMediaExporter(): MediaExporter {
    val fileSystem = koinInject<FileSystem>()
    return remember(fileSystem) { IosMediaExporter(fileSystem) }
}

/**
 * Saves pictures and videos to Photos with add-only access (Info.plist: NSPhotoLibraryAddUsageDescription). Photos reads
 * a file by its address, so each one goes through a short-lived decrypted copy (DecryptedFileCopies). Unlike Android,
 * iOS can't tell whether an item was saved before, so every item is saved.
 */
private class IosMediaExporter(
    private val fileSystem: FileSystem
) : MediaExporter {
    override suspend fun saveToCameraRoll(media: List<MediaExportItem>): Result<Int> =
        safeSuspendCall(logFailure = false) {
            check(requestAddAccess()) { "Photos access was not granted" }
            media.forEach { item -> save(item) }
            media.size
        }

    private suspend fun requestAddAccess(): Boolean =
        suspendCancellableCoroutine { continuation ->
            PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) { status ->
                continuation.resume(status == PHAuthorizationStatusAuthorized || status == PHAuthorizationStatusLimited)
            }
        }

    private suspend fun save(item: MediaExportItem) {
        val name = "sparrow-${item.id}.${fileExtensionFor(item.mimeType) ?: defaultExtension(item.type)}"
        val copy = withContext(ioDispatcher) { copyOf(item, name) }
        try {
            suspendCancellableCoroutine { continuation ->
                PHPhotoLibrary.sharedPhotoLibrary().performChanges(
                    changeBlock = {
                        val url = NSURL.fileURLWithPath(copy.toString())
                        when (item.type) {
                            MediaContentType.IMAGE -> PHAssetChangeRequest.creationRequestForAssetFromImageAtFileURL(url)
                            MediaContentType.VIDEO -> PHAssetChangeRequest.creationRequestForAssetFromVideoAtFileURL(url)
                        }
                    },
                    completionHandler = { success, error ->
                        if (success) {
                            continuation.resume(Unit)
                        } else {
                            continuation.resumeWithException(IllegalStateException(error?.localizedDescription ?: "Could not save to Photos"))
                        }
                    }
                )
            }
        } finally {
            DecryptedFileCopies.delete(copy)
        }
    }

    private fun copyOf(item: MediaExportItem, name: String): Path {
        val localFilePath = item.localFilePath
        return if (localFilePath != null) {
            DecryptedFileCopies.create(fileSystem, localFilePath.toPath(), name)
        } else {
            DecryptedFileCopies.create(requireNotNull(item.bytes) { "Media export bytes were not available" }, name)
        }
    }

    private fun defaultExtension(type: MediaContentType): String =
        when (type) {
            MediaContentType.IMAGE -> "jpg"
            MediaContentType.VIDEO -> "mp4"
        }
}
