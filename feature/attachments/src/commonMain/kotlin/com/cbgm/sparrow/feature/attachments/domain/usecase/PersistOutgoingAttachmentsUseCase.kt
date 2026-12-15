package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentMessageContext
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** Stores the attachment parts of a message the user is sending, ready for upload. */
class PersistOutgoingAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<List<MessagePart>> = repository.persistOutgoing(messageId, parts, context)
}
