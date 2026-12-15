package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalProfilePictureRepository
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

class GetMessageProfilePictureMetadataUseCase(
    private val repository: LocalProfilePictureRepository
) {
    suspend operator fun invoke(): Result<ProfilePictureMetadata> = repository.getMessageMetadata()
}
