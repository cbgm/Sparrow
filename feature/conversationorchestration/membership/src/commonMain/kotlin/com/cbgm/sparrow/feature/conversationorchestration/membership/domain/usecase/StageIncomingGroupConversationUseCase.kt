package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupConversationRepository

class StageIncomingGroupConversationUseCase(
    private val repository: GroupConversationRepository
) {
    suspend operator fun invoke(
        groupId: String,
        title: String,
        createdAtEpochMilliseconds: Long,
        updatedAtEpochMilliseconds: Long
    ): Result<Boolean> =
        repository.stageIncoming(
            groupId = groupId,
            title = title,
            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
            updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
        )
}
