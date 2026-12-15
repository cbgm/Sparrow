package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class DeclineGroupMembershipUseCase(
    private val repository: MembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(sourceId: String): Result<Unit> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.declineHandshake(sourceId, signer = signer).getOrThrow()
        }
}
