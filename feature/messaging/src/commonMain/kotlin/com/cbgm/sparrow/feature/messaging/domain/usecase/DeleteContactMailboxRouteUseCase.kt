package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Forgets a contact's mailbox route. */
class DeleteContactMailboxRouteUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<Unit> =
        repository.deleteRemote(contactId = contactId)
}
