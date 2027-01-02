package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.avatar.domain.usecase.ApplyContactProfilePictureUseCase

/** Profile pictures are best effort: a failure is logged and never fails the surrounding workflow. */
class ApplyPeerProfilePictureUseCase(
    private val applyContactProfilePicture: ApplyContactProfilePictureUseCase
) {
    private val logger = SparrowLog.withTag("ApplyPeerProfilePictureUseCase")

    suspend operator fun invoke(contactId: String, metadata: ProfilePictureMetadata): Result<Unit> =
        applyContactProfilePicture(
            contactId = contactId,
            changedAtEpochMilliseconds = metadata.changedAtEpochMilliseconds,
            hasPicture = metadata.hasPicture,
            bytes = metadata.payload?.bytes
        ).onFailure { error -> logger.warn(error) { "Could not store profile picture for $contactId" } }
}
