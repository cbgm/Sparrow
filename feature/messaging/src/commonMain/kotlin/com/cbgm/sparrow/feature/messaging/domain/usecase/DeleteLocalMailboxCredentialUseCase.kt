package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Forgets this device's mailbox credential for a contact. */
class DeleteLocalMailboxCredentialUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<Unit> =
        repository.deleteLocal(contactId = contactId)
}
