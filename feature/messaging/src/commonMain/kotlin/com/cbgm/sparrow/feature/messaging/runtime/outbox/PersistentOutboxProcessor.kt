package com.cbgm.sparrow.feature.messaging.runtime.outbox

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.domain.model.OutboxProcessingResult
import com.cbgm.sparrow.feature.messaging.domain.model.OutgoingWireAcceptance
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxDeliveryStateListener
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxProcessor
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Generic, persistent outbox lifecycle. Cross-feature preparation and routing
 * are supplied by orchestration; Messaging never decodes the application packet.
 */
class PersistentOutboxProcessor(
    private val protocolOutbox: ProtocolOutbox,
    private val send: suspend (ProtocolOutboxItem) -> Result<OutgoingWireAcceptance>,
    private val deliveryStateListener: OutboxDeliveryStateListener
) : OutboxProcessor {
    private val logger = SparrowLog.withTag("PersistentOutboxProcessor")

    override suspend fun processPending(limit: Int): Result<OutboxProcessingResult> =
        safeSuspendCall(logFailure = false) {
            require(limit > 0) { "Outbox processing limit must be positive" }
            val results = processByRecipient(protocolOutbox.getPending(limit).getOrThrow())
            OutboxProcessingResult(
                processedCount = results.size,
                sentCount = results.count { result -> result.isSuccess },
                failedCount = results.count { result -> result.isFailure }
            )
        }

    override suspend fun expireAccepted(): Result<Int> =
        safeSuspendCall(logFailure = false) {
            val expiredItems =
                protocolOutbox.expireSent(SystemClock.nowEpochMilliseconds()).getOrThrow()
            expiredItems.forEach { item ->
                deliveryStateListener.onExpired(item.packetId).getOrThrow()
            }
            expiredItems.size
        }

    private suspend fun processByRecipient(
        pendingItems: List<ProtocolOutboxItem>
    ): List<Result<Unit>> =
        coroutineScope {
            val slots = Semaphore(MAX_CONCURRENT_RECIPIENTS)
            pendingItems
                .groupBy(ProtocolOutboxItem::contactId)
                .values
                .map { recipientItems ->
                    async {
                        slots.withPermit {
                            recipientItems.map { item -> processItem(item) }
                        }
                    }
                }.awaitAll()
                .flatten()
        }

    private suspend fun processItem(item: ProtocolOutboxItem): Result<Unit> {
        protocolOutbox.markProcessing(item.id).getOrElse { error ->
            return Result.failure(error)
        }

        val sendResult =
            safeSuspendCall(logFailure = false) {
                deliveryStateListener.onProcessing(item.packetId).getOrThrow()
                send(item).getOrThrow()
            }
        if (sendResult.isFailure) {
            val failure = sendResult.exceptionOrNull()
            // Only a real cancellation of this coroutine leaves the packet PROCESSING for the next start; a
            // cancellation that merely surfaced from a failed send (for example a timeout) fails this packet.
            if (failure is CancellationException) currentCoroutineContext().ensureActive()
            return markFailed(item, failure)
        }

        val acceptance = sendResult.getOrThrow()
        protocolOutbox
            .markSent(item.id, acceptance.expiresAtEpochMilliseconds)
            .getOrElse { error -> return Result.failure(error) }
        logger.info { "Packet ${item.packetId.take(8)} accepted by the gateway (attempt ${item.attemptCount + 1})" }
        return deliveryStateListener.onSent(item.packetId)
    }

    private suspend fun markFailed(item: ProtocolOutboxItem, error: Throwable?): Result<Unit> {
        val errorMessage = error?.message ?: "Outgoing packet could not be sent"
        logger.warn { "Packet ${item.packetId.take(8)} not sent (attempt ${item.attemptCount + 1}): $errorMessage" }
        protocolOutbox
            .markFailed(item.id, errorMessage)
            .getOrElse { markFailedError -> return Result.failure(markFailedError) }
        deliveryStateListener
            .onFailed(item.packetId, errorMessage)
            .getOrElse { listenerError -> return Result.failure(listenerError) }
        return Result.failure(error ?: IllegalStateException(errorMessage))
    }

    private companion object {
        const val MAX_CONCURRENT_RECIPIENTS = 8
    }
}
