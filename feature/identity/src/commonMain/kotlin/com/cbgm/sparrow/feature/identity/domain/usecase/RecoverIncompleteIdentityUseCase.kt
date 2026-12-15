package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.model.IdentityStatus
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityChangeHandler
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeAllMailboxesUseCase

class RecoverIncompleteIdentityUseCase(
    private val identityRepository: IdentityRepository,
    private val localIdentityChangeHandler: LocalIdentityChangeHandler,
    private val revokeAllMailboxes: RevokeAllMailboxesUseCase
) {
    suspend operator fun invoke(): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            check(identityRepository.getStatus().getOrThrow() == IdentityStatus.INCOMPLETE) {
                "Local identity recovery is only valid for incomplete identity state"
            }
            // The mailboxes were made for the identity that is reset now.
            revokeAllMailboxes().getOrThrow()
            localIdentityChangeHandler.onLocalIdentityChanged().getOrThrow()
            identityRepository.resetIdentity().getOrThrow()
        }
}
