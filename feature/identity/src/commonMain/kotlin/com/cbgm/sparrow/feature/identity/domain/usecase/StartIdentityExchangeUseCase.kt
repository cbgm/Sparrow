package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchange
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

class StartIdentityExchangeUseCase(
    private val repository: IdentityExchangeRepository,
    private val getInviteProfilePictureMetadata: GetInviteProfilePictureMetadataUseCase
) {
    suspend operator fun invoke(peerId: String, invitationSenderLabel: String): Result<IdentityExchange?> =
        repository.start(peerId, invitationSenderLabel, profilePicture())

    /** A picture that can't be read is left out; the invitation still goes. */
    private suspend fun profilePicture(): ProfilePictureMetadata =
        getInviteProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
}
