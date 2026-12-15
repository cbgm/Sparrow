package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class AcceptGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(sourceId: String): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.acceptHandshake(sourceId, localIdentity = localIdentity).getOrThrow()
        }
}
