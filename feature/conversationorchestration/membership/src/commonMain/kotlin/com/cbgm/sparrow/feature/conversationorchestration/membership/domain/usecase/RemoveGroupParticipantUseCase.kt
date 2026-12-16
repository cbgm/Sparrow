package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.model.GroupParticipantRemoval
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupConversationRepository

class RemoveGroupParticipantUseCase(
    private val repository: GroupConversationRepository
) {
    suspend operator fun invoke(removal: GroupParticipantRemoval): Result<Unit> =
        repository.removeParticipant(removal = removal)
}
