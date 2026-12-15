package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository

/** Saves a group avatar only while the expected version is stored; false when another one was stored meanwhile. */
class SaveGroupAvatarIfVersionUseCase(
    private val repository: GroupAvatarRepository
) {
    suspend operator fun invoke(state: GroupAvatarState, expectedChangedAtEpochMilliseconds: Long): Result<Boolean> =
        repository.saveIfVersion(state, expectedChangedAtEpochMilliseconds)
}
