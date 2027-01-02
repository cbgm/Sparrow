package com.cbgm.sparrow.feature.membership.domain.usecase
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class ReceiveGroupLeaveRequestUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        memberContactId: String,
        leaveRequest: GroupLeaveRequest,
        context: GroupMembershipContext
    ): Result<GroupMemberRemovalResult> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveLeaveRequest(memberContactId, leaveRequest, context, localIdentity = localIdentity).getOrThrow()
        }
}
