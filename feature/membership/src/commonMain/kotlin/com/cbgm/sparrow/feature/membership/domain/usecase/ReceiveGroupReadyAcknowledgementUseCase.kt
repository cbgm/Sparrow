package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket

class ReceiveGroupReadyAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.receiveReadyAcknowledgement(memberContactId, packet, receivedAtEpochMilliseconds, signer = signer).getOrThrow()
        }
}
