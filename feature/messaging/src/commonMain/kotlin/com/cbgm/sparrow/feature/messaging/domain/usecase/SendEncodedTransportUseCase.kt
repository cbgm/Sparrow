package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.OutgoingWireAcceptance
import com.cbgm.sparrow.feature.messaging.domain.repository.OutgoingWireRepository

/** A generic transport operation. Routing, packet policy and key selection belong to orchestration. */
class SendEncodedTransportUseCase(
    private val repository: OutgoingWireRepository
) {
    suspend operator fun invoke(
        recipientRoutingId: String,
        encodedTransportPayload: String,
        /** Finds the contact's mailbox route; without it the route is looked up by [recipientRoutingId]. */
        recipientContactId: String? = null
    ): Result<OutgoingWireAcceptance> =
        safeSuspendCall(logFailure = false) {
            require(recipientRoutingId.isNotBlank()) { "Recipient routing ID is required" }
            require(encodedTransportPayload.isNotBlank()) { "Encoded transport payload is required" }
            repository
                .sendWithAcceptance(recipientRoutingId, encodedTransportPayload, recipientContactId)
                .getOrThrow()
        }
}
