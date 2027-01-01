package com.cbgm.sparrow.feature.attachments.data.mapper

import com.cbgm.sparrow.core.base.messagepart.data.dto.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.VideoDto
import com.cbgm.sparrow.feature.attachments.data.dto.MessagePartFileMetadataDto

internal fun MessagePartDto.toSavedFileMetadata(): MessagePartFileMetadataDto? =
    when (this) {
        is ImageDto -> MessagePartFileMetadataDto(isMedia = true, mimeType = mimeType)
        is VideoDto -> MessagePartFileMetadataDto(isMedia = true, mimeType = mimeType)
        is FileDto -> MessagePartFileMetadataDto(isMedia = false, mimeType = mimeType)
        else -> null
    }
