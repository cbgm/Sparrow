package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.Flow

/** The stored parts of [types] in a conversation, by message ID in the order the messages were stored. */
class ObserveConversationPartsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    operator fun invoke(
        conversationId: String,
        types: Set<MessageAttachmentType>
    ): Flow<Map<String, List<MessagePart>>> = repository.observeConversationParts(conversationId, types)
}
