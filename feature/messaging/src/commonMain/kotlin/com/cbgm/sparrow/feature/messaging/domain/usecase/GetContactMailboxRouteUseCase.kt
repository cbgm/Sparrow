package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute

/** The contact's mailbox route, or null. */
class GetContactMailboxRouteUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<MailboxDeliveryRoute?> =
        repository.remoteForContact(contactId = contactId)
}
