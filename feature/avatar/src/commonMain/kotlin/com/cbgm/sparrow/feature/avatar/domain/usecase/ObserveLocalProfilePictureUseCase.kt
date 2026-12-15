package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.model.LocalProfilePicture
import com.cbgm.sparrow.feature.avatar.domain.repository.ProfilePictureRepository
import kotlinx.coroutines.flow.Flow

/** This device's profile picture as it changes. */
class ObserveLocalProfilePictureUseCase(
    private val repository: ProfilePictureRepository
) {
    operator fun invoke(): Flow<LocalProfilePicture> = repository.observeLocal()
}
