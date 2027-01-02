package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivationAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class ReceiveGroupActivationAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        acknowledgement: GroupMemberActivationAcknowledgement,
        acknowledgingContactId: String,
        transportMode: String
    ): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveMemberActivationAcknowledgement(acknowledgement, acknowledgingContactId, transportMode, localIdentity = localIdentity).getOrThrow()
        }
}
