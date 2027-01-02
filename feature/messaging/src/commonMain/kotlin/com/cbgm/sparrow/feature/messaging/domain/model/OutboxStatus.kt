package com.cbgm.sparrow.feature.messaging.domain.model

enum class OutboxStatus {
    PENDING,
    PROCESSING,
    SENT,
    FAILED,
    EXPIRED,

    /** Historical recipient identity is retired; this packet must never be retried as-is. */
    QUARANTINED
}
