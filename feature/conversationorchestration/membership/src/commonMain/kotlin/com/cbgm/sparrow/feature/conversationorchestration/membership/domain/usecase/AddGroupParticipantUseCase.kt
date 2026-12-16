package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.model.GroupParticipantAddition
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupConversationRepository

class AddGroupParticipantUseCase(
    private val repository: GroupConversationRepository
) {
    suspend operator fun invoke(addition: GroupParticipantAddition): Result<Unit> =
        repository.addParticipant(addition = addition)
}
