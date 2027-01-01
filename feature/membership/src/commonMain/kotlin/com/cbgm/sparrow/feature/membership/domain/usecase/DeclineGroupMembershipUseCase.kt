package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository
import com.cbgm.sparrow.protocol.packet.OutgoingPacket

class DeclineGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(sourceId: String): Result<OutgoingPacket> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.declineHandshake(sourceId, localIdentity = localIdentity).getOrThrow()
        }
}
