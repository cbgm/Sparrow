package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.dao.ProtocolOutboxDao
import com.cbgm.sparrow.data.database.entity.ProtocolOutboxEntity
import com.cbgm.sparrow.feature.messaging.data.dto.OutboxEventDto
import com.cbgm.sparrow.feature.messaging.data.mapper.OutboxStatusMapper
import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxFailureEvent
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class RoomProtocolOutbox(
    private val outboxDao: ProtocolOutboxDao
) : ProtocolOutbox {
    override suspend fun enqueue(
        contactId: String,
        packetId: String,
        encodedPacket: ByteArray
    ): Result<ProtocolOutboxItem> {
        return safeSuspendCall(logFailure = false) {
            require(contactId.isNotBlank()) {
                "Contact ID must not be blank"
            }

            require(packetId.isNotBlank()) {
                "Packet ID must not be blank"
            }

            val existing = outboxDao.findByPacketId(packetId = packetId)

            if (existing != null) {
                check(existing.status != OutboxStatus.QUARANTINED.name) {
                    "Packet is bound to a retired recipient identity; create a new packet after authorization"
                }
                return@safeSuspendCall existing.toProtocolOutboxItem()
            }

            val now = SystemClock.nowEpochMilliseconds()

            val entity =
                ProtocolOutboxEntity(
                    id = IdGenerator.generate(prefix = "outbox"),
                    contactId = contactId,
                    packetId = packetId,
                    encodedPacket = encodedPacket,
                    status = OutboxStatus.PENDING.name,
                    attemptCount = 0,
                    lastError = null,
                    expiresAtEpochMilliseconds = null,
                    createdAtEpochMilliseconds = now,
                    updatedAtEpochMilliseconds = now
                )

            outboxDao.upsert(entity = entity)

            outboxDao
                .findByPacketId(packetId = packetId)
                ?.toProtocolOutboxItem()
                ?: error("Queued protocol packet could not be loaded")
        }
    }

    override fun observePending(): Flow<List<ProtocolOutboxItem>> =
        outboxDao
            .observePending()
            .map { entities ->
                entities.map { entity ->
                    entity.toProtocolOutboxItem()
                }
            }

    override fun observeTransportStates(): Flow<List<ProtocolOutboxItem>> =
        outboxDao.observeTransportStates().map { entities ->
            entities.map { entity -> entity.toProtocolOutboxItem() }
        }

    override fun observeUnacknowledgedFailures(): Flow<List<ProtocolOutboxFailureEvent>> =
        outboxDao.observeUnacknowledgedFailures().map { events ->
            events.map { event ->
                ProtocolOutboxFailureEvent(
                    eventId = event.eventId,
                    packetId = event.packetId,
                    encodedPacket = event.encodedPacket.copyOf(),
                    attemptCount = event.attemptCount,
                    errorMessage = event.errorMessage,
                    occurredAtEpochMilliseconds = event.occurredAtEpochMilliseconds
                )
            }
        }

    override suspend fun acknowledgeFailure(eventId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(eventId.isNotBlank()) { "Failure event ID must not be blank" }
            outboxDao.acknowledgeFailure(eventId)
        }

    override fun observeNextSentExpiry(): Flow<Long?> =
        outboxDao.observeNextSentExpiry()

    override suspend fun expireSent(nowEpochMilliseconds: Long): Result<List<ProtocolOutboxItem>> =
        safeSuspendCall(logFailure = false) {
            require(nowEpochMilliseconds >= 0L) { "Current time must not be negative" }

            outboxDao.findExpiredSent(nowEpochMilliseconds).mapNotNull { entity ->
                OutboxStatusMapper.requireTransition(
                    current = entity.status.toOutboxStatus(),
                    event = OutboxEventDto.DELIVERY_EXPIRED
                )

                val updated =
                    outboxDao.markExpired(
                        itemId = entity.id,
                        errorMessage = DELIVERY_EXPIRED_ERROR,
                        updatedAt = nowEpochMilliseconds
                    )
                if (updated == 0) {
                    null
                } else {
                    entity
                        .copy(
                            status = OutboxStatus.EXPIRED.name,
                            lastError = DELIVERY_EXPIRED_ERROR,
                            updatedAtEpochMilliseconds = nowEpochMilliseconds
                        ).toProtocolOutboxItem()
                }
            }
        }

    override suspend fun getPending(limit: Int): Result<List<ProtocolOutboxItem>> =
        safeSuspendCall(logFailure = false) {
            require(limit > 0) {
                "Pending-item limit must be positive"
            }

            outboxDao.getPending(limit = limit).map { entity -> entity.toProtocolOutboxItem() }
        }

    override suspend fun markProcessing(itemId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(itemId.isNotBlank()) {
                "Outbox item ID must not be blank"
            }

            val existing = outboxDao.findById(itemId = itemId) ?: error("Outbox item was not found")

            OutboxStatusMapper.requireTransition(
                current = existing.status.toOutboxStatus(),
                event = OutboxEventDto.PROCESSING_STARTED
            )

            check(
                outboxDao.markProcessing(
                    itemId = itemId,
                    updatedAt = SystemClock.nowEpochMilliseconds()
                ) == 1
            ) { "Outbox packet changed state before processing; refusing stale send" }
        }

    override suspend fun requeueInterrupted(): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            outboxDao.requeueInterrupted(
                updatedAt = SystemClock.nowEpochMilliseconds()
            )
        }

    override suspend fun retryFailed(): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            outboxDao.retryFailed(
                updatedAt = SystemClock.nowEpochMilliseconds()
            )
        }

    override suspend fun retryTransientFailed(nowEpochMilliseconds: Long): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(nowEpochMilliseconds >= 0L)
            outboxDao.retryTransientFailed(nowEpochMilliseconds)
        }.map { }

    override suspend fun findByPacketId(packetId: String): Result<ProtocolOutboxItem?> =
        safeSuspendCall(logFailure = false) {
            require(packetId.isNotBlank()) {
                "Packet ID must not be blank"
            }

            outboxDao.findByPacketId(packetId = packetId)?.toProtocolOutboxItem()
        }

    override suspend fun markSent(itemId: String): Result<Unit> =
        markSent(
            itemId = itemId,
            expiresAtEpochMilliseconds = Long.MAX_VALUE
        )

    override suspend fun markSent(
        itemId: String,
        expiresAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(itemId.isNotBlank()) {
                "Outbox item ID must not be blank"
            }
            require(expiresAtEpochMilliseconds > SystemClock.nowEpochMilliseconds()) {
                "Server delivery deadline must be in the future"
            }

            val existing = outboxDao.findById(itemId = itemId) ?: error("Outbox item was not found")

            OutboxStatusMapper.requireTransition(
                current = existing.status.toOutboxStatus(),
                event = OutboxEventDto.SEND_SUCCEEDED
            )

            outboxDao.markSent(
                itemId = itemId,
                expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
                updatedAt = SystemClock.nowEpochMilliseconds()
            )
        }

    override suspend fun markFailed(
        itemId: String,
        errorMessage: String
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(itemId.isNotBlank()) {
                "Outbox item ID must not be blank"
            }

            require(errorMessage.isNotBlank()) {
                "Error message must not be blank"
            }

            val existing = outboxDao.findById(itemId = itemId) ?: error("Outbox item was not found")

            OutboxStatusMapper.requireTransition(
                current = existing.status.toOutboxStatus(),
                event = OutboxEventDto.SEND_FAILED
            )

            outboxDao.markFailedWithEvent(
                itemId = itemId,
                errorMessage = errorMessage.take(MAX_ERROR_LENGTH),
                updatedAt = SystemClock.nowEpochMilliseconds()
            )
        }

    override suspend fun retry(itemId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(itemId.isNotBlank()) {
                "Outbox item ID must not be blank"
            }

            val existing = outboxDao.findById(itemId = itemId) ?: error("Outbox item was not found")

            OutboxStatusMapper.requireTransition(
                current = existing.status.toOutboxStatus(),
                event = OutboxEventDto.RETRY_REQUESTED
            )

            outboxDao.retry(
                itemId = itemId,
                updatedAt = SystemClock.nowEpochMilliseconds()
            )
        }

    override suspend fun resend(packetId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(packetId.isNotBlank()) {
                "Packet ID must not be blank"
            }

            val existing = outboxDao.findByPacketId(packetId = packetId) ?: return@safeSuspendCall

            when (existing.status.toOutboxStatus()) {
                OutboxStatus.PENDING,
                OutboxStatus.PROCESSING -> Unit

                OutboxStatus.QUARANTINED ->
                    error("Packet belongs to a retired recipient identity and cannot be resent")

                OutboxStatus.SENT,
                OutboxStatus.FAILED,
                OutboxStatus.EXPIRED -> {
                    val updatedRows =
                        outboxDao.requeueForResend(
                            packetId = packetId,
                            updatedAt = SystemClock.nowEpochMilliseconds()
                        )
                    if (updatedRows == 0) {
                        val refreshed = outboxDao.findByPacketId(packetId = packetId)
                        check(
                            refreshed != null &&
                                refreshed.status.toOutboxStatus() in
                                setOf(OutboxStatus.PENDING, OutboxStatus.PROCESSING)
                        ) {
                            "Outbox packet could not be re-queued for resend"
                        }
                    }
                }
            }
        }

    private fun ProtocolOutboxEntity.toProtocolOutboxItem(): ProtocolOutboxItem =
        ProtocolOutboxItem(
            id = id,
            contactId = contactId,
            packetId = packetId,
            encodedPacket = encodedPacket.copyOf(),
            status = status.toOutboxStatus(),
            attemptCount = attemptCount,
            lastError = lastError,
            expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
            updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
        )

    private fun String.toOutboxStatus(): OutboxStatus =
        when (this) {
            OutboxStatus.PENDING.name -> OutboxStatus.PENDING

            OutboxStatus.PROCESSING.name -> OutboxStatus.PROCESSING

            OutboxStatus.SENT.name -> OutboxStatus.SENT

            OutboxStatus.FAILED.name -> OutboxStatus.FAILED

            OutboxStatus.EXPIRED.name -> OutboxStatus.EXPIRED

            OutboxStatus.QUARANTINED.name -> OutboxStatus.QUARANTINED

            else -> error("Unknown outbox status: $this")
        }

    private companion object {
        const val MAX_ERROR_LENGTH = 1_000
        const val DELIVERY_EXPIRED_ERROR = "Server delivery retention expired"
    }
}
