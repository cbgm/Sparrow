package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.packet.profile.ProfilePicturePayload
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.avatar.domain.usecase.GetLocalProfilePictureUseCase

/**
 * What a message says about this device's profile picture: its version always, the image only for a week after it
 * changed, so contacts that missed the change get it without every message carrying it.
 */
class GetMessageProfilePictureMetadataUseCase(
    private val getLocalProfilePicture: GetLocalProfilePictureUseCase
) {
    suspend operator fun invoke(): Result<ProfilePictureMetadata> =
        safeSuspendCall(logFailure = false) {
            val picture = getLocalProfilePicture().getOrThrow()
            val age = (SystemClock.nowEpochMilliseconds() - picture.changedAtEpochMilliseconds).coerceAtLeast(0L)
            val includeBytes =
                picture.hasPicture &&
                    picture.changedAtEpochMilliseconds > 0L &&
                    age <= RECENT_CHANGE_WINDOW_MILLISECONDS
            ProfilePictureMetadata(
                changedAtEpochMilliseconds = picture.changedAtEpochMilliseconds,
                hasPicture = picture.hasPicture,
                payload = picture.bytes?.takeIf { includeBytes }?.let { bytes -> ProfilePicturePayload(bytes.copyOf()) }
            )
        }

    private companion object {
        const val RECENT_CHANGE_WINDOW_MILLISECONDS = 7L * 24L * 60L * 60L * 1_000L
    }
}
