package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Stores a contact's mailbox route unless a newer one is stored. */
class SaveContactMailboxRouteUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String, route: MailboxDeliveryRoute): Result<Unit> =
        repository.saveRemote(contactId = contactId, route = route)
}
