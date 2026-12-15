package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute

/** The mailbox route of the contact with this routing ID, or null. */
class FindMailboxRouteByRoutingIdUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(routingId: String): Result<MailboxDeliveryRoute?> =
        repository.remoteForRecipientRoutingId(routingId = routingId)
}
