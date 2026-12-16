package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository

/** Stores what a contact sent about its picture, unless a newer version is stored. */
class ApplyContactProfilePictureUseCase(
    private val repository: ProfilePictureRepository
) {
    suspend operator fun invoke(
        contactId: String,
        changedAtEpochMilliseconds: Long,
        hasPicture: Boolean,
        bytes: ByteArray?
    ): Result<Unit> = repository.applyContactPicture(contactId, changedAtEpochMilliseconds, hasPicture, bytes)
}
