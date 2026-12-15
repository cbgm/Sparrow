package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class PromoteGroupMemberUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext
    ): Result<GroupMemberPromotionResult> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.promoteMember(groupId, contactId, context, localIdentity = localIdentity).getOrThrow()
        }
}
