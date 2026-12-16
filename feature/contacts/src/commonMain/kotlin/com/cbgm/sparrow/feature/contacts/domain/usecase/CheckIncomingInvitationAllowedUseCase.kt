package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall

/**
 * Blocked contacts never reach the inbox; unknown senders only when the user allows invitations from them.
 * An explicit invitation is deliverable in both identity-setup modes.
 */
class CheckIncomingInvitationAllowedUseCase(
    private val getBlockUnknownContactInvites: GetBlockUnknownContactInvitesUseCase,
    private val isContactBlocked: IsContactBlockedUseCase
) {
    suspend operator fun invoke(peerId: String, wasKnownPeerAtReceive: Boolean?): Result<Boolean> =
        safeSuspendCall(logFailure = false) {
            val blocked = isContactBlocked(peerId).getOrThrow()
            val blockUnknown = getBlockUnknownContactInvites().getOrThrow()
            val unknown = wasKnownPeerAtReceive == false
            !(blocked || (blockUnknown && unknown))
        }
}
