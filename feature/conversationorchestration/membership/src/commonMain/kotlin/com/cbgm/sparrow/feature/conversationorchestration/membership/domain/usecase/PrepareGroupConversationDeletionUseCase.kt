package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository

class PrepareGroupConversationDeletionUseCase(
    private val repository: GroupIncomingConversationRepository
) {
    suspend operator fun invoke(groupId: String): Result<Unit> =
        repository.prepareDeletion(groupId = groupId)
}
