package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository

class FinishGroupConversationDeletionUseCase(
    private val repository: GroupIncomingConversationRepository
) {
    suspend operator fun invoke(groupId: String, deletedAtEpochMilliseconds: Long): Result<Unit> =
        repository.finishDeletion(
            groupId = groupId,
            deletedAtEpochMilliseconds = deletedAtEpochMilliseconds
        )
}
