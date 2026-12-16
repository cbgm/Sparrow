package com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.repository.MessageConversationRepository

/** The group a stored message belongs to, or null for a direct message or an unknown one. */
class FindGroupIdForMessageUseCase(
    private val repository: MessageConversationRepository
) {
    suspend operator fun invoke(messageId: String): Result<String?> = repository.findGroupIdForMessage(messageId)
}
