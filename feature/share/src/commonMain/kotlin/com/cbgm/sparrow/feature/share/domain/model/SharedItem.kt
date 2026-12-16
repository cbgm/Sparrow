package com.cbgm.sparrow.feature.share.domain.model

/** One photo, video or file another app handed to Sparrow. */
data class SharedItem(
    val reference: String,
    val mimeType: String
)
