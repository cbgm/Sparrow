package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.Flow

/** A group's expenses and payment transfers in creation order. */
class ObserveExpenseStateUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    operator fun invoke(conversationId: String): Flow<List<MessagePart>> = repository.observeExpenseState(conversationId)
}
