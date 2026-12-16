package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

class InitializeOwnedGroupSecurityUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(
        groupId: String,
        createdAtEpochMilliseconds: Long,
        localSigningKeyPair: LocalSigningKeyPair
    ): Result<Unit> =
        repository.initializeOwnedGroup(
            groupId = groupId,
            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
            localSigningKeyPair = localSigningKeyPair
        )
}
