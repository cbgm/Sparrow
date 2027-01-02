package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.packet.profile.ProfilePicturePayload
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.domain.usecase.GetLocalProfilePictureUseCase

/** What an invitation says about this device's profile picture: always with the image, so the new contact has it. */
class GetInviteProfilePictureMetadataUseCase(
    private val getLocalProfilePicture: GetLocalProfilePictureUseCase
) {
    suspend operator fun invoke(): Result<ProfilePictureMetadata> =
        safeSuspendCall(logFailure = false) {
            val picture = getLocalProfilePicture().getOrThrow()
            ProfilePictureMetadata(
                changedAtEpochMilliseconds = picture.changedAtEpochMilliseconds,
                hasPicture = picture.hasPicture,
                payload = picture.bytes?.let { bytes -> ProfilePicturePayload(bytes.copyOf()) }
            )
        }
}
