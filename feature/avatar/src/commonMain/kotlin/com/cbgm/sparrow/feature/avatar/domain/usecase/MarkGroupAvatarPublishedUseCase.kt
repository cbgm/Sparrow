package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository

/** Clears the unpublished mark of a group avatar while that version is still stored. */
class MarkGroupAvatarPublishedUseCase(
    private val repository: GroupAvatarRepository
) {
    suspend operator fun invoke(groupId: String, changedAtEpochMilliseconds: Long): Result<Unit> =
        repository.markPublished(groupId, changedAtEpochMilliseconds)
}
