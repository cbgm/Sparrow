package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.membership.domain.model.PendingMembershipInvite
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class FindPendingGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val groupMembershipRepository: GroupMembershipRepository
) {
    suspend operator fun invoke(groupId: String, peerId: String): Result<PendingMembershipInvite?> =
        safeSuspendCall(logFailure = false) {
            val security = groupMembershipRepository.getVerificationMembershipContext(groupId).getOrThrow().security
            check(security?.isLocalAdmin == true) { "Only a group admin can add members" }
            repository.findPendingHandshake(groupId, peerId).getOrThrow()
        }
}
