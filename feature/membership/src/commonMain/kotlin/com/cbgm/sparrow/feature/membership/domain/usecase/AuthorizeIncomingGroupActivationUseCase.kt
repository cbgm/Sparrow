package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket

class AuthorizeIncomingGroupActivationUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String
    ): Result<Boolean> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.authorizeIncomingActivation(
                packet,
                ownerContactId,
                ownerSigningPublicKey,
                transportMode,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
