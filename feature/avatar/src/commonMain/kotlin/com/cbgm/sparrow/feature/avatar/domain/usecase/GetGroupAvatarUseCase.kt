package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository

/** A group's stored avatar with its version and publish state. */
class GetGroupAvatarUseCase(
    private val repository: GroupAvatarRepository
) {
    suspend operator fun invoke(groupId: String): Result<GroupAvatarState> = repository.get(groupId)
}
