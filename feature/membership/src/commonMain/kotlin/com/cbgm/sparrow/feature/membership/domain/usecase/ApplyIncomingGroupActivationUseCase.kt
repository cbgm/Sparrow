package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivation
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class ApplyIncomingGroupActivationUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        activation: GroupMemberActivation,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long
    ): Result<Boolean> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.applyIncomingActivation(
                activation,
                ownerContactId,
                ownerSigningPublicKey,
                transportMode,
                memberContactId,
                receivedAtEpochMilliseconds,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
