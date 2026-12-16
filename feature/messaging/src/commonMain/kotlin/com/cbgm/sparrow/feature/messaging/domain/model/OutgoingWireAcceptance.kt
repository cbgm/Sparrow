package com.cbgm.sparrow.feature.messaging.domain.model

/**
 * Server acknowledgement for one accepted wire envelope.
 *
 * [expiresAtEpochMilliseconds] is the server-declared deadline until which the
 * accepted envelope remains eligible for delivery. Until that deadline the
 * server owns delivery retries; the client must not invent an earlier failure.
 */
data class OutgoingWireAcceptance(
    val expiresAtEpochMilliseconds: Long
) {
    init {
        require(expiresAtEpochMilliseconds > 0L) {
            "Wire acceptance expiry must be positive"
        }
    }
}
