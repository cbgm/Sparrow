package com.cbgm.sparrow.feature.attachments.data.model

import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto

/** A message part whose file is stored on this device, with the time its message was written. */
internal data class LocalAttachmentDto(
    val part: MessagePartDto,
    val createdAtEpochMilliseconds: Long
)
