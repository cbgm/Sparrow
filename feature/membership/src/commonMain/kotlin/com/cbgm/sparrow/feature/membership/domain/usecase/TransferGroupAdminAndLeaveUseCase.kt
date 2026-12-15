package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupLocalMembershipEnd
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class TransferGroupAdminAndLeaveUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext
    ): Result<GroupLocalMembershipEnd> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.transferAdminAndLeave(groupId, contactId, context, signer = signer).getOrThrow()
        }
}
