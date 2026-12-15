package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** Completes interrupted uploads of an outgoing message before it is sent. */
class PrepareOutgoingAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(messageId: String): Result<List<MessagePart>> = repository.prepareOutgoing(messageId)
}
