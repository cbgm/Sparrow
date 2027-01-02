package com.cbgm.sparrow.feature.conversationorchestration.membership.runtime

import com.cbgm.sparrow.core.util.flow.collectUntilHandled
import com.cbgm.sparrow.core.util.flow.retryWithBackoff
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.membership.domain.model.PendingGroupPacket
import com.cbgm.sparrow.feature.membership.domain.usecase.DeletePendingGroupPacketUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObservePendingGroupPacketsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase

/**
 * Moves the packets Membership saved with its state changes into the outbox for the app's lifetime. A packet is
 * deleted only after it sits in the outbox, so a stop in between only queues it again, which the outbox ignores.
 */
class PendingGroupPacketForwarder internal constructor(
    private val observePendingGroupPackets: ObservePendingGroupPacketsUseCase,
    private val deletePendingGroupPacket: DeletePendingGroupPacketUseCase,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase
) {
    private val logger = SparrowLog.withTag("PendingGroupPacketForwarder")

    suspend fun run() {
        observePendingGroupPackets().retryWithBackoff().collectUntilHandled { packets ->
            packets.map { packet -> forward(packet) }.all { it }
        }
    }

    private suspend fun forward(packet: PendingGroupPacket): Boolean =
        safeSuspendCall(logFailure = false) {
            enqueueProtocolPacket(packet.contactId, packet.packetId, packet.encodedPacket).getOrThrow()
            deletePendingGroupPacket(packet.packetId).getOrThrow()
        }.onFailure { error ->
            logger.error(error) { "Group packet ${packet.packetId.take(8)} could not be queued" }
        }.isSuccess
}
