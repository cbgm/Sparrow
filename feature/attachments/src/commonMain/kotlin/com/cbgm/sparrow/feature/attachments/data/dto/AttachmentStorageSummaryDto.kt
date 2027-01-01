package com.cbgm.sparrow.feature.attachments.data.dto

import com.cbgm.sparrow.core.base.messagepart.data.dto.MessagePartDto

internal data class AttachmentStorageSummaryDto(
    val conversationId: String,
    val displayName: String,
    val isGroup: Boolean,
    val parts: List<MessagePartDto>
)
