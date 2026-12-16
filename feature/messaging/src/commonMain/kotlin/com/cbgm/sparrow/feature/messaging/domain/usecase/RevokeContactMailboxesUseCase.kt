package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Revokes a contact's mailboxes; a revocation the node does not take now stays pending. */
class RevokeContactMailboxesUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<Unit> = repository.revokeForContact(contactId)
}
