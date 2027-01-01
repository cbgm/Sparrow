package com.cbgm.sparrow.feature.messaging.data.mapper

import com.cbgm.sparrow.feature.messaging.data.dto.OutboxEventDto
import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus

internal object OutboxStatusMapper {
    /** Returns null when an event is not valid for the current persisted state. */
    fun transition(
        current: OutboxStatus,
        event: OutboxEventDto
    ): OutboxStatus? =
        when (current to event) {
            OutboxStatus.PENDING to OutboxEventDto.PROCESSING_STARTED,
            OutboxStatus.FAILED to OutboxEventDto.PROCESSING_STARTED -> OutboxStatus.PROCESSING

            OutboxStatus.PROCESSING to OutboxEventDto.SEND_SUCCEEDED -> OutboxStatus.SENT
            OutboxStatus.PROCESSING to OutboxEventDto.SEND_FAILED -> OutboxStatus.FAILED

            OutboxStatus.SENT to OutboxEventDto.DELIVERY_EXPIRED -> OutboxStatus.EXPIRED

            OutboxStatus.FAILED to OutboxEventDto.RETRY_REQUESTED,
            OutboxStatus.EXPIRED to OutboxEventDto.RETRY_REQUESTED -> OutboxStatus.PENDING

            OutboxStatus.PROCESSING to OutboxEventDto.RECOVERY_REQUESTED -> OutboxStatus.PENDING

            else -> null
        }

    fun requireTransition(
        current: OutboxStatus,
        event: OutboxEventDto
    ): OutboxStatus =
        transition(current, event)
            ?: error("Invalid outbox transition: $current + $event")
}
