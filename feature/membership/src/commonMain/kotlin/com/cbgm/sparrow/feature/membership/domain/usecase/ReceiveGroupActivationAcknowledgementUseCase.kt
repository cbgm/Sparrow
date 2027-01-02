package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class ReceiveGroupActivationAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String
    ): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveMemberActivationAcknowledgement(packet, acknowledgingContactId, transportMode, localIdentity = localIdentity).getOrThrow()
        }
}
