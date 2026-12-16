package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket

class ReceiveGroupReadyAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveReadyAcknowledgement(memberContactId, packet, receivedAtEpochMilliseconds, localIdentity = localIdentity).getOrThrow()
        }
}
