package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class ReceiveGroupReadyAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        memberContactId: String,
        acknowledgement: GroupReadyAcknowledgement,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveReadyAcknowledgement(memberContactId, acknowledgement, receivedAtEpochMilliseconds, localIdentity = localIdentity).getOrThrow()
        }
}
