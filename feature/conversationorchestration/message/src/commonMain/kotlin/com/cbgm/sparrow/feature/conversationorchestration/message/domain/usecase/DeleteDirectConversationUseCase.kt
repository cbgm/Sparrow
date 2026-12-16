package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectConversationRepository

class DeleteDirectConversationUseCase(
    private val repository: DirectConversationRepository
) {
    suspend operator fun invoke(conversationId: String): Result<Unit> =
        repository.delete(conversationId = conversationId)
}
