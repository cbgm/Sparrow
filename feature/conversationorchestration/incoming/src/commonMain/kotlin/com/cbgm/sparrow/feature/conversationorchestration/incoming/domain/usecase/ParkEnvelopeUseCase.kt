package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.DeferredPacketWait
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.repository.ParkedEnvelopeRepository

/** Keeps an envelope that arrived too early until [wait] is met. */
class ParkEnvelopeUseCase(
    private val repository: ParkedEnvelopeRepository
) {
    suspend operator fun invoke(
        envelopeId: String,
        senderRoutingId: String,
        encodedTransportPayload: String,
        wait: DeferredPacketWait
    ): Result<Unit> = repository.park(envelopeId, senderRoutingId, encodedTransportPayload, wait)
}
