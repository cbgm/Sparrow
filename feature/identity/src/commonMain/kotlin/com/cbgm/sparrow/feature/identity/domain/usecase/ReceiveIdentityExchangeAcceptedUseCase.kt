package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeAcceptance
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

class ReceiveIdentityExchangeAcceptedUseCase(
    private val repository: IdentityExchangeRepository,
    private val getRemoteIdentity: GetRemoteIdentityUseCase,
    private val revokeContactMailboxes: RevokeContactMailboxesUseCase,
    private val getInviteProfilePictureMetadata: GetInviteProfilePictureMetadataUseCase
) {
    suspend operator fun invoke(context: IncomingPacketContext, acceptance: IdentityExchangeAcceptance): Result<Unit> =
        revokingMailboxesOnKeyChange(context.contactId, getRemoteIdentity, revokeContactMailboxes) {
            repository.receiveAccepted(context, acceptance, profilePicture())
        }

    /** A picture that can't be read is left out; the invitation still goes. */
    private suspend fun profilePicture(): ProfilePictureMetadata =
        getInviteProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
}
