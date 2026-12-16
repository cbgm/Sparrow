package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.hasKeys
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase

/**
 * Runs [change] on the stored keys of [peerId] and, when it replaced keys that were stored before, revokes the
 * contact's mailboxes: they were made for the old keys. Not revoked keys fail the call; the new keys stay stored.
 */
internal suspend fun <T> revokingMailboxesOnKeyChange(
    peerId: String,
    getRemoteIdentity: GetRemoteIdentityUseCase,
    revokeContactMailboxes: RevokeContactMailboxesUseCase,
    change: suspend () -> Result<T>
): Result<T> {
    val before = getRemoteIdentity(peerId).getOrElse { error -> return Result.failure(error) }
    val result = change()
    if (result.isFailure || before == null) return result
    val after = getRemoteIdentity(peerId).getOrElse { error -> return Result.failure(error) }
    if (after != null && !after.hasKeys(before.encryptionPublicKey, before.signingPublicKey)) {
        revokeContactMailboxes(peerId).onFailure { error -> return Result.failure(error) }
    }
    return result
}
