package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.PendingRemoteIdentityChangeRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase

/**
 * Explicit, one-tap approval of the exact proposed keys visible in the Mailbox. The contact's mailboxes, made for its
 * old keys, are revoked before the keys are replaced; if that fails, the confirmed change stays pending for a retry.
 */
class ApprovePendingRemoteIdentityChangeUseCase(
    private val repository: PendingRemoteIdentityChangeRepository,
    private val revokeContactMailboxes: RevokeContactMailboxesUseCase
) {
    suspend operator fun invoke(
        peerId: String,
        invitationId: String,
        presentedSigningFingerprint: String,
        presentedEncryptionFingerprint: String
    ): Result<Unit> =
        repository.confirmReplacement(peerId, invitationId, presentedSigningFingerprint, presentedEncryptionFingerprint)
            .mapCatching { revokeContactMailboxes(peerId).getOrThrow() }
            .mapCatching { repository.replaceConfirmedIdentity(peerId, invitationId).getOrThrow() }
}
