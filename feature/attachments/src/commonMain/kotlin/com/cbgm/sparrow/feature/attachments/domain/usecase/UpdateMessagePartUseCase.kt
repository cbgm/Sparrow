package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** Replaces a stored part of a message, for example a poll after a vote. */
class UpdateMessagePartUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(messageId: String, part: MessagePart): Result<Unit> =
        repository.updateMessagePart(messageId, part)
}
