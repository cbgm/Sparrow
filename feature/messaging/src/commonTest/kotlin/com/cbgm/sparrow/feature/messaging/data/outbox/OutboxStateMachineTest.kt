package com.cbgm.sparrow.feature.messaging.data.outbox

import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class OutboxStateMachineTest {
    @Test
    fun oldIdentityPacketQuarantineIsTerminal() {
        OutboxEvent.entries.forEach { event ->
            assertNull(
                OutboxStateMachine.transition(OutboxStatus.QUARANTINED, event),
                "Quarantined old-identity packet must reject $event"
            )
        }
    }

    @Test
    fun successfulSendFollowsExpectedTransitions() {
        val processing =
            OutboxStateMachine.requireTransition(
                current = OutboxStatus.PENDING,
                event = OutboxEvent.PROCESSING_STARTED
            )
        val sent =
            OutboxStateMachine.requireTransition(
                current = processing,
                event = OutboxEvent.SEND_SUCCEEDED
            )

        assertEquals(OutboxStatus.PROCESSING, processing)
        assertEquals(OutboxStatus.SENT, sent)
    }

    @Test
    fun failedSendCanBeRetried() {
        val failed =
            OutboxStateMachine.requireTransition(
                current = OutboxStatus.PROCESSING,
                event = OutboxEvent.SEND_FAILED
            )
        val pending =
            OutboxStateMachine.requireTransition(
                current = failed,
                event = OutboxEvent.RETRY_REQUESTED
            )

        assertEquals(OutboxStatus.FAILED, failed)
        assertEquals(OutboxStatus.PENDING, pending)
    }

    @Test
    fun acceptedEnvelopeCanExpireAndThenBeRetried() {
        val expired =
            OutboxStateMachine.requireTransition(
                current = OutboxStatus.SENT,
                event = OutboxEvent.DELIVERY_EXPIRED
            )
        val pending =
            OutboxStateMachine.requireTransition(
                current = expired,
                event = OutboxEvent.RETRY_REQUESTED
            )

        assertEquals(OutboxStatus.EXPIRED, expired)
        assertEquals(OutboxStatus.PENDING, pending)
    }

    @Test
    fun sentItemCannotMoveBackToTransientFailure() {
        assertFailsWith<IllegalStateException> {
            OutboxStateMachine.requireTransition(
                current = OutboxStatus.SENT,
                event = OutboxEvent.SEND_FAILED
            )
        }
    }

    @Test
    fun interruptedProcessingReturnsToPending() {
        assertEquals(
            expected = OutboxStatus.PENDING,
            actual =
                OutboxStateMachine.requireTransition(
                    current = OutboxStatus.PROCESSING,
                    event = OutboxEvent.RECOVERY_REQUESTED
                )
        )
    }

    @Test
    fun pendingAcceptsOnlyProcessingStarted() {
        OutboxEvent.entries
            .filterNot { event -> event == OutboxEvent.PROCESSING_STARTED }
            .forEach { event ->
                assertNull(
                    actual =
                        OutboxStateMachine.transition(
                            current = OutboxStatus.PENDING,
                            event = event
                        ),
                    message = "PENDING must reject $event"
                )
            }
    }

    @Test
    fun sentAcceptsOnlyDeliveryExpiry() {
        OutboxEvent.entries
            .filterNot { event -> event == OutboxEvent.DELIVERY_EXPIRED }
            .forEach { event ->
                assertNull(
                    actual =
                        OutboxStateMachine.transition(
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
                OutboxStateMachine.transition(
                    current = OutboxStatus.FAILED,
                    event = OutboxEvent.RETRY_REQUESTED
                )
        )
        assertEquals(
            expected = OutboxStatus.PROCESSING,
            actual =
                OutboxStateMachine.transition(
                    current = OutboxStatus.FAILED,
                    event = OutboxEvent.PROCESSING_STARTED
                )
        )
    }
}
