package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository

/** Sets this device's profile picture, always newer than the one it replaces. */
class SetLocalProfilePictureUseCase(
    private val repository: ProfilePictureRepository
) {
    suspend operator fun invoke(bytes: ByteArray): Result<Unit> {
        require(bytes.isNotEmpty()) { "Profile picture must not be empty" }

        val previousChangedAt =
            repository
                .getLocal()
                .getOrElse { failure ->
                    SparrowLog.error("SetLocalProfilePictureUseCase", "Could not load existing profile picture", failure)
                    return Result.failure(failure)
                }
                .changedAtEpochMilliseconds

        val changedAt =
            maxOf(
                SystemClock.nowEpochMilliseconds(),
                previousChangedAt + 1L
            )

        return repository.saveLocal(
            bytes = bytes,
            changedAtEpochMilliseconds = changedAt
        )
    }
}
