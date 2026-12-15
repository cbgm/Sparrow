package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationMembershipSnapshot
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import kotlinx.coroutines.flow.Flow

class ObserveGroupConversationMembershipUseCase(
    private val repository: GroupMembershipRepository
) {
    operator fun invoke(groupId: String): Flow<GroupConversationMembershipSnapshot> =
        repository.observeConversationMembership(groupId)
}
