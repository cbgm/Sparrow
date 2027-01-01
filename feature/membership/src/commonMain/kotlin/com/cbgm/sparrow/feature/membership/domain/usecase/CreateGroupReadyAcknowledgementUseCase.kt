package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket

class CreateGroupReadyAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        epoch: Int,
        welcomePacketId: String
    ): Result<GroupReadyAcknowledgementPacket> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.createGroupReadyAcknowledgement(
                groupId = groupId,
                epoch = epoch,
                welcomePacketId = welcomePacketId,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
