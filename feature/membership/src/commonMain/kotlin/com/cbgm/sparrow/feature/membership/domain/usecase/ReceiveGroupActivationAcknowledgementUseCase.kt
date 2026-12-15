package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket

class ReceiveGroupActivationAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String
    ): Result<Unit> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.receiveMemberActivationAcknowledgement(packet, acknowledgingContactId, transportMode, signer = signer).getOrThrow()
        }
}
