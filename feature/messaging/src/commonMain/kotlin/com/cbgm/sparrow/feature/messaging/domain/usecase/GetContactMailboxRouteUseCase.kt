package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** The contact's mailbox route, or null. */
class GetContactMailboxRouteUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<MailboxDeliveryRoute?> =
        repository.remoteForContact(contactId = contactId)
}
