package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket

class CreateGroupActivationAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        packet: GroupMemberActivatedPacket,
        acknowledgedAtEpochMilliseconds: Long
    ): Result<GroupMemberActivationAcknowledgementPacket> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.createGroupActivationAcknowledgement(
                packet = packet,
                acknowledgedAtEpochMilliseconds = acknowledgedAtEpochMilliseconds,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
