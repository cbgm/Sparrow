package com.cbgm.sparrow.feature.media.device

import com.cbgm.sparrow.core.util.format.toReadableByteSize
import com.cbgm.sparrow.feature.media.data.datasource.PickedFileDataSource
import com.cbgm.sparrow.feature.media.data.model.PickedFileDto
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL

/** Reads a document the system document picker granted (a security-scoped file URL). */
@OptIn(ExperimentalForeignApi::class)
internal class IosPickedFileDataSource : PickedFileDataSource {
    override suspend fun read(
        reference: String,
        maxByteSize: Long
    ): PickedFileDto {
        require(maxByteSize > 0L) { "Invalid file size limit" }
        val url = requireNotNull(NSURL(string = reference)) { "File reference is invalid" }
        val path = requireNotNull(url.path) { "File has no path" }
        val scoped = url.startAccessingSecurityScopedResource()
        try {
            val manager = NSFileManager.defaultManager
            val attributes = requireNotNull(manager.attributesOfItemAtPath(path, error = null)) { "File is not readable" }
            val byteSize = (attributes[NSFileSize] as? NSNumber)?.longLongValue ?: 0L
            val name = path.substringAfterLast('/').ifBlank { "file" }
            require(byteSize <= maxByteSize) {
                "$name is too large (${byteSize.toReadableByteSize()}, maximum ${maxByteSize.toReadableByteSize()})"
            }
            val bytes = requireNotNull(manager.contentsAtPath(path)) { "File is not readable" }.toByteArray()
            require(bytes.size.toLong() <= maxByteSize) { "File exceeds the maximum size" }
            return PickedFileDto(sourceReference = reference, displayName = name, mimeType = mimeType(path), bytes = bytes)
        } finally {
            if (scoped) url.stopAccessingSecurityScopedResource()
        }
    }

    private fun mimeType(path: String): String =
        when (path.substringAfterLast('.', missingDelimiterValue = "").lowercase()) {
            "pdf" -> "application/pdf"
            "txt", "log" -> "text/plain"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "heic" -> "image/heic"
            "mp4" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
}
