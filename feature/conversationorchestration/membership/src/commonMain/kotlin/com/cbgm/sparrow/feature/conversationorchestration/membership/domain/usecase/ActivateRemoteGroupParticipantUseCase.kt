package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.model.GroupParticipantActivation
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupConversationRepository

class ActivateRemoteGroupParticipantUseCase(
    private val repository: GroupConversationRepository
) {
    suspend operator fun invoke(activation: GroupParticipantActivation): Result<Unit> =
        repository.activateRemoteParticipant(activation = activation)
}
