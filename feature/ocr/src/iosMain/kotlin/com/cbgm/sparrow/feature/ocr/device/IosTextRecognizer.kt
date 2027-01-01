package com.cbgm.sparrow.feature.ocr.device

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.ocr.data.dto.RecognizedTextLineDto
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate

/** Reads the picture through [fileSystem], which decrypts Sparrow's encrypted files, and hands Vision its bytes. */
@OptIn(ExperimentalForeignApi::class)
internal class IosTextRecognizer(
    private val fileSystem: FileSystem
) : TextRecognizer {
    override suspend fun recognize(localFilePath: String): Result<List<RecognizedTextLineDto>> =
        safeSuspendCall {
            withContext(Dispatchers.Default) {
                val request = VNRecognizeTextRequest()
                request.recognitionLevel = VNRequestTextRecognitionLevelAccurate
                request.usesLanguageCorrection = true
                val bytes = fileSystem.read(localFilePath.toPath()) { readByteArray() }
                require(bytes.isNotEmpty()) { "The picture is empty" }
                val data = bytes.usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong()) }
                val handler = VNImageRequestHandler(data = data, options = emptyMap<Any?, Any?>())
                check(handler.performRequests(listOf(request), error = null)) {
                    "Text recognition failed"
                }
                request.results.orEmpty().mapNotNull { result ->
                    (result as? VNRecognizedTextObservation)?.toRecognizedTextLine()
                }
            }
        }

    private fun VNRecognizedTextObservation.toRecognizedTextLine(): RecognizedTextLineDto? {
        val text = (topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string ?: return null
        return boundingBox.useContents {
            RecognizedTextLineDto(
                text = text,
                left = origin.x.toFloat(),
                top = (1.0 - origin.y - size.height).toFloat(),
                right = (origin.x + size.width).toFloat(),
                bottom = (1.0 - origin.y).toFloat()
            )
        }
    }
}
