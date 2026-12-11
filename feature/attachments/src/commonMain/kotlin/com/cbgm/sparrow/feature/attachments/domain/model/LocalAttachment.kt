package com.cbgm.sparrow.feature.attachments.domain.model

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart

/** A message part whose file is stored on this device, with the time its message was written. */
data class LocalAttachment(
    val part: MessagePart,
    val createdAtEpochMilliseconds: Long
)
