package com.cbgm.sparrow.feature.media.device

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import com.cbgm.sparrow.core.util.format.toReadableByteSize
import com.cbgm.sparrow.feature.media.data.datasource.PickedFileDataSource
import com.cbgm.sparrow.feature.media.data.model.PickedFileDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Reads a document the system file picker granted (`content://` URI). The app needs no storage permission: the
 * picker gives it access to exactly the files the user chose.
 */
internal class AndroidPickedFileDataSource(
    private val context: Context
) : PickedFileDataSource {
    override suspend fun read(
        reference: String,
        maxByteSize: Long
    ): PickedFileDto =
        withContext(Dispatchers.IO) {
            require(maxByteSize > 0L) { "Invalid file size limit" }
            val uri = reference.toUri()
            val (name, size) = nameAndSize(uri)
            if (size != null) require(size <= maxByteSize) { tooLarge(name, size, maxByteSize) }
            val bytes = readAtMost(uri, maxByteSize, name)
            PickedFileDto(
                sourceReference = reference,
                displayName = name,
                mimeType = mimeType(uri, name),
                bytes = bytes
            )
        }

    private fun nameAndSize(uri: Uri): Pair<String, Long?> =
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                name.orEmpty().ifBlank { FALLBACK_NAME } to size
            } ?: (FALLBACK_NAME to null)

    // The size the provider reports may be missing or wrong, so the read itself stops past the limit.
    private fun readAtMost(
        uri: Uri,
        maxByteSize: Long,
        name: String
    ): ByteArray {
        val input = checkNotNull(context.contentResolver.openInputStream(uri)) { "File is not readable" }
        return input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                require(total <= maxByteSize) { tooLarge(name, total, maxByteSize) }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    private fun mimeType(
        uri: Uri,
        name: String
    ): String =
        context.contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"

    private fun tooLarge(
        name: String,
        size: Long,
        maxByteSize: Long
    ): String = "$name is too large (${size.toReadableByteSize()}, maximum ${maxByteSize.toReadableByteSize()})"

    private companion object {
        const val FALLBACK_NAME = "file"
        const val BUFFER_BYTES = 64 * 1024
    }
}
