package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupConversationRepository
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext

class GetGroupMembershipContextUseCase(
    private val repository: GroupConversationRepository
) {
    suspend operator fun invoke(groupId: String): Result<GroupMembershipContext> =
        repository.getMembershipContext(groupId = groupId)
}
