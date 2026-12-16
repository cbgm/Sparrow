package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository

/** Forgets a group's avatar on this device. */
class DeleteLocalGroupAvatarUseCase(
    private val repository: GroupAvatarRepository
) {
    suspend operator fun invoke(groupId: String): Result<Unit> = repository.deleteLocal(groupId)
}
