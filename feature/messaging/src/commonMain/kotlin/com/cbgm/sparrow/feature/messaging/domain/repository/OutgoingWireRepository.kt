package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.OutgoingWireAcceptance

/** Sends one completely encoded Sparrow transport payload. */
interface OutgoingWireRepository {
    suspend fun send(
        recipientAddress: String,
        encodedTransportPayload: String
    ): Result<Unit>

    /** Sends and returns the server-owned delivery deadline. */
    suspend fun sendWithAcceptance(
        recipientAddress: String,
        encodedTransportPayload: String,
        recipientContactId: String? = null
    ): Result<OutgoingWireAcceptance>
}
