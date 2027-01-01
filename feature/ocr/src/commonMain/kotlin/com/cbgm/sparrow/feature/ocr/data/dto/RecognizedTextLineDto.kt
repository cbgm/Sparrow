package com.cbgm.sparrow.feature.ocr.data.dto

internal data class RecognizedTextLineDto(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)
