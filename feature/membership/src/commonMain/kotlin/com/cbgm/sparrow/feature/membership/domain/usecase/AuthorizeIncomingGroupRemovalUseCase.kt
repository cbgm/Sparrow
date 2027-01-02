package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class AuthorizeIncomingGroupRemovalUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        packet: GroupMemberRemovedPacket,
        senderContactId: String
    ): Result<Boolean> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.authorizeIncomingGroupRemoval(
                packet,
                senderContactId,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
