package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectConversationRepository

class FindDirectConversationIdUseCase(
    private val repository: DirectConversationRepository
) {
    suspend operator fun invoke(contactId: String): Result<String?> =
        repository.findConversationId(contactId = contactId)
}
