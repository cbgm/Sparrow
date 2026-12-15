package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeAcceptance
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext

class ReceiveIdentityExchangeAcceptedUseCase(
    private val repository: IdentityExchangeRepository,
    private val getRemoteIdentity: GetRemoteIdentityUseCase,
    private val revokeContactMailboxes: RevokeContactMailboxesUseCase
) {
    suspend operator fun invoke(context: IncomingPacketContext, acceptance: IdentityExchangeAcceptance): Result<Unit> =
        revokingMailboxesOnKeyChange(context.contactId, getRemoteIdentity, revokeContactMailboxes) {
            repository.receiveAccepted(context, acceptance)
        }
}
