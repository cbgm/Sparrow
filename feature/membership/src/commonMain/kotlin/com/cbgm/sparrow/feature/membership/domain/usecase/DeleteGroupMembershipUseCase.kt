package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class DeleteGroupMembershipUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        context: GroupMembershipContext
    ): Result<Long> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.delete(groupId, context, signer = signer).getOrThrow()
        }
}
