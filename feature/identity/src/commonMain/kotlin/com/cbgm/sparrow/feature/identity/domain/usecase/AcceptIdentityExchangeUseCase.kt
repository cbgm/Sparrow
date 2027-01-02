package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository

class AcceptIdentityExchangeUseCase(
    private val repository: IdentityExchangeRepository,
    private val getInviteProfilePictureMetadata: GetInviteProfilePictureMetadataUseCase
) {
    suspend operator fun invoke(exchangeId: String): Result<Unit> = repository.accept(exchangeId, profilePicture())

    /** A picture that can't be read is left out; the invitation still goes. */
    private suspend fun profilePicture(): ProfilePictureMetadata =
        getInviteProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
}
