package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Marks the contact's mailbox credential for revocation. */
class MarkLocalMailboxRevocationPendingUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<Unit> =
        repository.markLocalRevocationPending(contactId = contactId)
}
