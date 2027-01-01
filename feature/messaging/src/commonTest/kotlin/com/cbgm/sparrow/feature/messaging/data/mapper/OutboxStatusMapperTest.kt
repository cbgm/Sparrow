package com.cbgm.sparrow.feature.messaging.data.mapper

import com.cbgm.sparrow.feature.messaging.data.dto.OutboxEventDto
import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class OutboxStatusMapperTest {
    @Test
    fun oldIdentityPacketQuarantineIsTerminal() {
        OutboxEventDto.entries.forEach { event ->
            assertNull(
                OutboxStatusMapper.transition(OutboxStatus.QUARANTINED, event),
                "Quarantined old-identity packet must reject $event"
            )
        }
    }

    @Test
    fun successfulSendFollowsExpectedTransitions() {
        val processing =
            OutboxStatusMapper.requireTransition(
                current = OutboxStatus.PENDING,
                event = OutboxEventDto.PROCESSING_STARTED
            )
        val sent =
            OutboxStatusMapper.requireTransition(
                current = processing,
                event = OutboxEventDto.SEND_SUCCEEDED
            )

        assertEquals(OutboxStatus.PROCESSING, processing)
        assertEquals(OutboxStatus.SENT, sent)
    }

    @Test
    fun failedSendCanBeRetried() {
        val failed =
            OutboxStatusMapper.requireTransition(
                current = OutboxStatus.PROCESSING,
                event = OutboxEventDto.SEND_FAILED
            )
        val pending =
            OutboxStatusMapper.requireTransition(
                current = failed,
                event = OutboxEventDto.RETRY_REQUESTED
            )

        assertEquals(OutboxStatus.FAILED, failed)
        assertEquals(OutboxStatus.PENDING, pending)
    }

    @Test
    fun acceptedEnvelopeCanExpireAndThenBeRetried() {
        val expired =
            OutboxStatusMapper.requireTransition(
                current = OutboxStatus.SENT,
                event = OutboxEventDto.DELIVERY_EXPIRED
            )
        val pending =
            OutboxStatusMapper.requireTransition(
                current = expired,
                event = OutboxEventDto.RETRY_REQUESTED
            )

        assertEquals(OutboxStatus.EXPIRED, expired)
        assertEquals(OutboxStatus.PENDING, pending)
    }

    @Test
    fun sentItemCannotMoveBackToTransientFailure() {
        assertFailsWith<IllegalStateException> {
            OutboxStatusMapper.requireTransition(
                current = OutboxStatus.SENT,
                event = OutboxEventDto.SEND_FAILED
            )
        }
    }

    @Test
    fun interruptedProcessingReturnsToPending() {
        assertEquals(
            expected = OutboxStatus.PENDING,
            actual =
                OutboxStatusMapper.requireTransition(
                    current = OutboxStatus.PROCESSING,
                    event = OutboxEventDto.RECOVERY_REQUESTED
                )
        )
    }

    @Test
    fun pendingAcceptsOnlyProcessingStarted() {
        OutboxEventDto.entries
            .filterNot { event -> event == OutboxEventDto.PROCESSING_STARTED }
            .forEach { event ->
                assertNull(
                    actual =
                        OutboxStatusMapper.transition(
                            current = OutboxStatus.PENDING,
                            event = event
                        ),
                    message = "PENDING must reject $event"
                )
            }
    }

    @Test
    fun sentAcceptsOnlyDeliveryExpiry() {
        OutboxEventDto.entries
            .filterNot { event -> event == OutboxEventDto.DELIVERY_EXPIRED }
            .forEach { event ->
                assertNull(
                    actual =
                        OutboxStatusMapper.transition(
                            current = OutboxStatus.SENT,
                            event = event
                        ),
                    message = "SENT must reject $event"
                )
            }
    }

    @Test
    fun failedStateCanBeRetriedOrProcessedAgain() {
        assertEquals(
            expected = OutboxStatus.PENDING,
            actual =
                OutboxStatusMapper.transition(
                    current = OutboxStatus.FAILED,
                    event = OutboxEventDto.RETRY_REQUESTED
                )
        )
        assertEquals(
            expected = OutboxStatus.PROCESSING,
            actual =
                OutboxStatusMapper.transition(
                    current = OutboxStatus.FAILED,
                    event = OutboxEventDto.PROCESSING_STARTED
                )
        )
    }
}
