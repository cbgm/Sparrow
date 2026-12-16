package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class DeclineGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(sourceId: String): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.declineHandshake(sourceId, localIdentity = localIdentity).getOrThrow()
        }
}
