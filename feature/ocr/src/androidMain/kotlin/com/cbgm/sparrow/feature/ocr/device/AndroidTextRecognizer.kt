package com.cbgm.sparrow.feature.ocr.device

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.ocr.data.dto.RecognizedTextLineDto
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Reads the image through the app's [fileSystem], so encrypted files are decrypted in memory only. */
internal class AndroidTextRecognizer(
    private val fileSystem: FileSystem
) : TextRecognizer {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun recognize(localFilePath: String): Result<List<RecognizedTextLineDto>> =
        safeSuspendCall {
            val image =
                withContext(Dispatchers.IO) {
                    InputImage.fromBitmap(readUprightBitmap(localFilePath), 0)
                }
            recognizer.process(image).await().toRecognizedTextLines()
        }

    // Like InputImage.fromFilePath: decoded and turned upright by its EXIF orientation.
    private fun readUprightBitmap(localFilePath: String): Bitmap {
        val bytes = fileSystem.read(localFilePath.toPath()) { readByteArray() }
        val bitmap = checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Image could not be decoded" }
        val rotation = ExifInterface(ByteArrayInputStream(bytes)).rotationDegrees
        if (rotation == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun Text.toRecognizedTextLines(): List<RecognizedTextLineDto> =
        textBlocks.flatMap { block -> block.lines }.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            RecognizedTextLineDto(
                text = line.text,
                left = box.left.toFloat(),
                top = box.top.toFloat(),
                right = box.right.toFloat(),
                bottom = box.bottom.toFloat()
            )
        }

    private suspend fun <T> Task<T>.await(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result -> continuation.resume(result) }
            addOnFailureListener { error -> continuation.resumeWithException(error) }
            addOnCanceledListener { continuation.cancel() }
        }
}
