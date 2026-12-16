package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase

class AcceptRemoteIdentityHandshakeUseCase(
    private val repository: IdentityExchangeRepository,
    private val getRemoteIdentity: GetRemoteIdentityUseCase,
    private val revokeContactMailboxes: RevokeContactMailboxesUseCase
) {
    suspend operator fun invoke(
        contactId: String,
        encryptionPublicKey: ByteArray,
        signingPublicKey: ByteArray
    ): Result<Unit> =
        revokingMailboxesOnKeyChange(contactId, getRemoteIdentity, revokeContactMailboxes) {
            repository.acceptRemoteIdentity(
                peerId = contactId,
                encryptionPublicKey = encryptionPublicKey,
                signingPublicKey = signingPublicKey
            )
        }
}
