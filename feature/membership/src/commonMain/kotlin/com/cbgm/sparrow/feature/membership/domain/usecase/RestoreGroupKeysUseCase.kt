package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

/** Stores the group keys of a backup on this device. */
class RestoreGroupKeysUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(keys: List<GroupKeyMaterial>): Result<Unit> = repository.restoreGroupKeys(keys)
}
