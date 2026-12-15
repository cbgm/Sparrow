package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeOffer
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext

class ReceiveIdentityExchangeUseCase(
    private val repository: IdentityExchangeRepository,
    private val getRemoteIdentity: GetRemoteIdentityUseCase,
    private val revokeContactMailboxes: RevokeContactMailboxesUseCase
) {
    suspend operator fun invoke(
        context: IncomingPacketContext,
        offer: IdentityExchangeOffer,
        wasKnownPeerAtReceive: Boolean
    ): Result<Unit> =
        revokingMailboxesOnKeyChange(context.contactId, getRemoteIdentity, revokeContactMailboxes) {
            repository.receiveExchange(context, offer, wasKnownPeerAtReceive)
        }

    /**
     * Resume an identity-change invitation that the user already approved. This path
     * must never expose the original challenge as another normal Mailbox invitation.
     */
    suspend fun acceptApproved(
        context: IncomingPacketContext,
        offer: IdentityExchangeOffer,
        wasKnownPeerAtReceive: Boolean
    ): Result<Unit> =
        revokingMailboxesOnKeyChange(context.contactId, getRemoteIdentity, revokeContactMailboxes) {
            repository.acceptApprovedIncomingExchange(context, offer, wasKnownPeerAtReceive)
        }
}
