package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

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
