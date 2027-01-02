package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.MembershipDeclineResult
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class ReceiveGroupMembershipDeclineUseCase(
    private val repository: MembershipRepository
) {
    suspend operator fun invoke(
        peerId: String,
        decline: GroupInviteDecline
    ): Result<MembershipDeclineResult?> =
        repository.receiveDecline(peerId, decline)
}
