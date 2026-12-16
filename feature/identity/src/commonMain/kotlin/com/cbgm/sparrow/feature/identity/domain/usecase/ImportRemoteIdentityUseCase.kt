package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.RemoteIdentityOrigin
import com.cbgm.sparrow.feature.identity.domain.model.RemoteIdentityUpdate
import com.cbgm.sparrow.feature.identity.domain.repository.RemoteIdentityImportRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase

class ImportRemoteIdentityUseCase(
    private val repository: RemoteIdentityImportRepository,
    private val getRemoteIdentity: GetRemoteIdentityUseCase,
    private val revokeContactMailboxes: RevokeContactMailboxesUseCase
) {
    suspend operator fun invoke(
        peerId: String,
        encryptionPublicKey: ByteArray,
        signingPublicKey: ByteArray,
        origin: RemoteIdentityOrigin
    ): Result<RemoteIdentityUpdate> =
        revokingMailboxesOnKeyChange(peerId, getRemoteIdentity, revokeContactMailboxes) {
            repository.storeRemoteIdentity(
                contactId = peerId,
                encryptionPublicKey = encryptionPublicKey,
                signingPublicKey = signingPublicKey,
                origin = origin
            )
        }
}
