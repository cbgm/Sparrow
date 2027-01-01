package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

/** Deletes the keys of a group this device left or deleted. */
class DeleteGroupKeysUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(groupId: String): Result<Unit> = repository.deleteGroupKeys(groupId)
}
