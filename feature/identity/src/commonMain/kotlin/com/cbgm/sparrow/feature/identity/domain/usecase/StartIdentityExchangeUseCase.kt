package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchange
import com.cbgm.sparrow.feature.identity.domain.model.InviteOutboxState
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindProtocolOutboxItemUseCase

class StartIdentityExchangeUseCase(
    private val repository: IdentityExchangeRepository,
    private val getInviteProfilePictureMetadata: GetInviteProfilePictureMetadataUseCase,
    private val findProtocolOutboxItem: FindProtocolOutboxItemUseCase
) {
    suspend operator fun invoke(peerId: String, invitationSenderLabel: String): Result<IdentityExchange?> =
        safeSuspendCall(logFailure = false) {
            repository.start(peerId, invitationSenderLabel, profilePicture(), activeInviteOutboxState(peerId)).getOrThrow()
        }

    /** A still waiting invite is kept while the outbox has not given up on it. */
    private suspend fun activeInviteOutboxState(peerId: String): InviteOutboxState? {
        val packetId = repository.findActiveInvitePacketId(peerId).getOrThrow() ?: return null
        return InviteOutboxState(packetId, findProtocolOutboxItem(packetId).getOrThrow()?.status)
    }

    /** A picture that can't be read is left out; the invitation still goes. */
    private suspend fun profilePicture(): ProfilePictureMetadata =
        getInviteProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
}
