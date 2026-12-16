package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.model.LocalProfilePicture
import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository

/** This device's profile picture. */
class GetLocalProfilePictureUseCase(
    private val repository: ProfilePictureRepository
) {
    suspend operator fun invoke(): Result<LocalProfilePicture> = repository.getLocal()
}
