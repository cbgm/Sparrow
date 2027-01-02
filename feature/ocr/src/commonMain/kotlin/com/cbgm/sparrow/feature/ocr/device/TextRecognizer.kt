package com.cbgm.sparrow.feature.ocr.device

import com.cbgm.sparrow.feature.ocr.data.dto.RecognizedTextLineDto

internal interface TextRecognizer {
    suspend fun recognize(localFilePath: String): Result<List<RecognizedTextLineDto>>
}
