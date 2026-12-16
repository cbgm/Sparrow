package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository
import kotlinx.coroutines.flow.Flow

/** The attachment parts of the given messages, by message ID. */
class ObserveMessageAttachmentPartsUseCase(
    private val repository: MessageAttachmentRepository
) {
    operator fun invoke(messageIds: List<String>): Flow<Map<String, List<MessagePart>>> =
        repository.observePartsByMessageIds(messageIds)
}
