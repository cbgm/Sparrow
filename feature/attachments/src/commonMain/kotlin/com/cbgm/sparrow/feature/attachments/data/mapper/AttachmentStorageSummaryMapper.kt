package com.cbgm.sparrow.feature.attachments.data.mapper

import com.cbgm.sparrow.core.base.messagepart.data.dto.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.VoiceDto
import com.cbgm.sparrow.feature.attachments.data.dto.AttachmentStorageSummaryDto
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentStorageSummary

internal fun AttachmentStorageSummaryDto.toAttachmentStorageSummary(): AttachmentStorageSummary {
    val storedParts = parts.filter { part ->
        part is ImageDto || part is VideoDto || part is FileDto || part is VoiceDto
    }
    return AttachmentStorageSummary(
        conversationId = conversationId,
        displayName = displayName,
        isGroup = isGroup,
        mediaCount = storedParts.count { part -> part is ImageDto || part is VideoDto },
        fileCount = storedParts.count { part -> part is FileDto },
        voiceCount = storedParts.count { part -> part is VoiceDto },
        byteSize = storedParts.sumOf(MessagePartDto::byteSize)
    )
}

private val MessagePartDto.byteSize: Long
    get() =
        when (this) {
            is ImageDto -> byteSize
            is VideoDto -> byteSize
            is FileDto -> byteSize
            is VoiceDto -> byteSize
            else -> 0L
        }
