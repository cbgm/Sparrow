package com.cbgm.sparrow.feature.share.domain.model

import com.cbgm.sparrow.feature.media.domain.model.MediaSelection

/**
 * What another app shared, ready for a chat's composer. [skippedCount] counts the items that could not be added
 * (unreadable, too large, or past the attachment limits).
 */
data class SharedContent(
    val text: String,
    val media: List<MediaSelection>,
    val skippedCount: Int
)
