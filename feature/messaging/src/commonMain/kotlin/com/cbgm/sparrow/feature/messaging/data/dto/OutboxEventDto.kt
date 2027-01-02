package com.cbgm.sparrow.feature.messaging.data.dto

internal enum class OutboxEventDto {
    PROCESSING_STARTED,
    SEND_SUCCEEDED,
    SEND_FAILED,
    DELIVERY_EXPIRED,
    RETRY_REQUESTED,
    RECOVERY_REQUESTED
}
