package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInviteReceivedPacket

class ReceiveIncomingGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        peerId: String,
        packet: GroupInvitePacket,
        receivedAtEpochMilliseconds: Long,
        shouldStage: Boolean
    ): Result<GroupInviteReceivedPacket> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveIncomingOffer(
                peerId = peerId,
                packet = packet,
                receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                shouldStage = shouldStage,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
