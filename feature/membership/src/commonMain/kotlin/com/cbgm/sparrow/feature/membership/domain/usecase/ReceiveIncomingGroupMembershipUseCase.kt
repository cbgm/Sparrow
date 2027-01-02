package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class ReceiveIncomingGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        peerId: String,
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long,
        shouldStage: Boolean
    ): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveIncomingOffer(
                peerId = peerId,
                invite = invite,
                receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                shouldStage = shouldStage,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
