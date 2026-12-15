package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectConversationRepository

class FindDirectConversationContactIdUseCase(
    private val repository: DirectConversationRepository
) {
    suspend operator fun invoke(conversationId: String): Result<String?> =
        repository.findContactId(conversationId = conversationId)
}
