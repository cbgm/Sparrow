package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket

class ApplyIncomingGroupActivationUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long
    ): Result<Boolean> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.applyIncomingActivation(
                packet,
                ownerContactId,
                ownerSigningPublicKey,
                transportMode,
                memberContactId,
                receivedAtEpochMilliseconds,
                signer = signer
            ).getOrThrow()
        }
}
