package com.cbgm.sparrow.feature.media.device

import com.cbgm.sparrow.feature.media.data.datasource.GalleryMediaDataSource
import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL

/**
 * Reads a photo or video another app opened in Sparrow ("Open in Sparrow"), by its file address, and prepares it like
 * a pick from the photo library.
 */
@OptIn(ExperimentalForeignApi::class)
class IosGalleryMediaDataSource : GalleryMediaDataSource {
    override suspend fun read(
        reference: String,
        config: GalleryPickerConfig
    ): GalleryMedia {
        val url = requireNotNull(NSURL.URLWithString(reference)) { "Shared media reference is invalid" }
        val path = requireNotNull(url.path) { "Shared media has no path" }
        // Files opened in place stay in the other app's storage and need its access grant while they are read.
        val scoped = url.startAccessingSecurityScopedResource()
        try {
            val data = requireNotNull(NSData.dataWithContentsOfURL(url)) { "Shared media is not readable" }
            val mimeType = mimeTypeOfFile(path)
            return if (mimeType.startsWith("video/")) decodeGalleryVideo(data, config, mimeType) else decodeGalleryImage(data, config)
        } finally {
            if (scoped) url.stopAccessingSecurityScopedResource()
        }
    }
}
