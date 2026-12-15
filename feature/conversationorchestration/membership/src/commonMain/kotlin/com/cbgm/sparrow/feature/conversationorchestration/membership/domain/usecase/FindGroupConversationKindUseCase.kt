package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.model.GroupConversationKind
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupConversationRepository

class FindGroupConversationKindUseCase(
    private val repository: GroupConversationRepository
) {
    suspend operator fun invoke(groupId: String): Result<GroupConversationKind> =
        repository.findKind(groupId = groupId)
}
