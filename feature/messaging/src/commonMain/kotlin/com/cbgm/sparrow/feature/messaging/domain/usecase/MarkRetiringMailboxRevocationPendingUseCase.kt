package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Marks the contact's retiring mailbox credentials for revocation. */
class MarkRetiringMailboxRevocationPendingUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<Unit> =
        repository.markRetiringRevocationPending(contactId = contactId)
}
