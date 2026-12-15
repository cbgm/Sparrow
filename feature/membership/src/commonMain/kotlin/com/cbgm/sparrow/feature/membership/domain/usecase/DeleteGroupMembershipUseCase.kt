package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class DeleteGroupMembershipUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        context: GroupMembershipContext
    ): Result<Long> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.delete(groupId, context, localIdentity = localIdentity).getOrThrow()
        }
}
