package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository

/** Removes this device's profile picture; the removal is newer than the picture it replaces. */
class RemoveLocalProfilePictureUseCase(
    private val repository: ProfilePictureRepository
) {
    suspend operator fun invoke(): Result<Unit> {
        val previousChangedAt =
            repository
                .getLocal()
                .getOrElse { failure ->
                    SparrowLog.error("RemoveLocalProfilePictureUseCase", "Could not load existing profile picture", failure)
                    return Result.failure(failure)
                }
                .changedAtEpochMilliseconds

        val changedAt =
            maxOf(
                SystemClock.nowEpochMilliseconds(),
                previousChangedAt + 1L
            )

        return repository.removeLocal(changedAtEpochMilliseconds = changedAt)
    }
}
