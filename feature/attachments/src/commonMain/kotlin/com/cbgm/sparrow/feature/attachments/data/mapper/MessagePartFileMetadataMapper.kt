package com.cbgm.sparrow.feature.attachments.data.mapper

import com.cbgm.sparrow.core.base.messagepart.data.dto.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.VideoDto

internal data class MessagePartFileMetadata(
    val isMedia: Boolean,
    val mimeType: String
)

internal fun MessagePartDto.toSavedFileMetadata(): MessagePartFileMetadata? =
    when (this) {
        is ImageDto -> MessagePartFileMetadata(isMedia = true, mimeType = mimeType)
        is VideoDto -> MessagePartFileMetadata(isMedia = true, mimeType = mimeType)
        is FileDto -> MessagePartFileMetadata(isMedia = false, mimeType = mimeType)
        else -> null
    }
