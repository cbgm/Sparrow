package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository

class GetGroupParticipantIdsUseCase(
    private val repository: GroupIncomingConversationRepository
) {
    suspend operator fun invoke(groupId: String): Result<List<String>> =
        repository.getParticipantIds(groupId = groupId)
}
