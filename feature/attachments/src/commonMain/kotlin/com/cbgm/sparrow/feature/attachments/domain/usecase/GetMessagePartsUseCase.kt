package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** The attachment parts stored for a message. */
class GetMessagePartsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(messageId: String): Result<List<MessagePart>> = repository.messageParts(messageId)
}
