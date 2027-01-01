package com.cbgm.sparrow.feature.media.device

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.scale
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Turns a granted image or video URI into gallery media: images normalized to the limits, videos with a preview. */
internal fun decodeGalleryMedia(
    context: Context,
    uri: Uri,
    config: GalleryPickerConfig
): GalleryMedia {
    val mimeType = context.contentResolver.getType(uri).orEmpty()
    return when {
        mimeType.startsWith("image/") -> decodeGalleryImage(context, uri, config)
        mimeType.startsWith("video/") -> decodeGalleryVideo(context, uri, mimeType, config)
        else -> error("Selected gallery item is not a supported image or video")
    }
}

private fun decodeGalleryImage(
    context: Context,
    uri: Uri,
    config: GalleryPickerConfig
): GalleryMedia {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxDimension = config.maxImageDimension
            if (maxDimension != null) {
                val sourceWidth = info.size.width
                val sourceHeight = info.size.height
                val longestSide = max(sourceWidth, sourceHeight)
                if (longestSide > maxDimension) {
                    val scale = maxDimension.toDouble() / longestSide.toDouble()
                    decoder.setTargetSize(
                        (sourceWidth * scale).roundToInt().coerceAtLeast(1),
                        (sourceHeight * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }

    val bytes = encodeImage(bitmap, config.maxImageBytes)
    return GalleryMedia(
        type = MediaContentType.IMAGE,
        bytes = bytes,
        mimeType = "image/jpeg",
        sourceReference = uri.toString(),
        width = bitmap.width,
        height = bitmap.height
    )
}

private fun decodeGalleryVideo(
    context: Context,
    uri: Uri,
    mimeType: String,
    config: GalleryPickerConfig
): GalleryMedia {
    val maxVideoBytes = config.maxVideoBytes
    if (maxVideoBytes != null) {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
            val knownLength = descriptor.length
            require(knownLength < 0L || knownLength <= maxVideoBytes) {
                "Selected video exceeds $maxVideoBytes bytes"
            }
        }
    }

    val bytes =
        context.contentResolver.openInputStream(uri)?.use { input ->
            ByteArrayOutputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (maxVideoBytes != null) {
                        require(total <= maxVideoBytes) {
                            "Selected video exceeds $maxVideoBytes bytes"
                        }
                    }
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
        } ?: error("Selected video could not be opened")

    var width: Int? = null
    var height: Int? = null
    var durationMilliseconds: Long? = null
    var previewBytes: ByteArray? = null
    safeCall(logFailure = false) {
        MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(context, uri)
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            durationMilliseconds =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val previewTimeUs =
                durationMilliseconds
                    ?.takeIf { it > 0L }
                    ?.let { duration -> minOf(duration / 3L, VIDEO_PREVIEW_TIME_MILLISECONDS) * 1_000L }
                    ?: 0L
            previewBytes =
                retriever
                    .getFrameAtTime(previewTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?.let(::encodeVideoPreview)
        }
    }

    return GalleryMedia(
        type = MediaContentType.VIDEO,
        bytes = bytes,
        mimeType = mimeType.ifBlank { "video/mp4" },
        sourceReference = uri.toString(),
        previewBytes = previewBytes,
        width = width?.takeIf { it > 0 },
        height = height?.takeIf { it > 0 },
        durationMilliseconds = durationMilliseconds?.takeIf { it >= 0L }
    )
}

private fun encodeVideoPreview(bitmap: Bitmap): ByteArray {
    val longestSide = max(bitmap.width, bitmap.height)
    val previewBitmap =
        if (longestSide > VIDEO_PREVIEW_MAX_DIMENSION) {
            val scale = VIDEO_PREVIEW_MAX_DIMENSION.toDouble() / longestSide.toDouble()
            bitmap.scale(
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            )
        } else {
            bitmap
        }

    return ByteArrayOutputStream().use { output ->
        check(previewBitmap.compress(Bitmap.CompressFormat.JPEG, VIDEO_PREVIEW_JPEG_QUALITY, output)) {
            "Selected video preview could not be encoded"
        }
        output.toByteArray()
    }
}

private fun encodeImage(
    bitmap: Bitmap,
    maxBytes: Int?
): ByteArray {
    for (quality in JPEG_QUALITIES) {
        val bytes =
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    "Selected image could not be encoded"
                }
                output.toByteArray()
            }
        if (maxBytes == null || bytes.size <= maxBytes) return bytes
    }
    error("Selected image is too large after normalization")
}

private const val VIDEO_PREVIEW_MAX_DIMENSION = 320
private const val VIDEO_PREVIEW_TIME_MILLISECONDS = 1_000L
private const val VIDEO_PREVIEW_JPEG_QUALITY = 76
private val JPEG_QUALITIES = listOf(90, 84, 78, 72, 66, 60)
