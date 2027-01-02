package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime

import com.cbgm.sparrow.core.util.flow.collectUntilHandled
import com.cbgm.sparrow.core.util.flow.retryWithBackoff
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.model.PendingIdentityPacket
import com.cbgm.sparrow.feature.identity.domain.usecase.DeletePendingIdentityPacketUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePendingIdentityPacketsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindProtocolOutboxItemUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ResendProtocolPacketUseCase

/**
 * Moves the packets Identity saved with its state changes into the outbox for the app's lifetime. A packet is
 * deleted only after the outbox has it, so a stop in between only handles it again.
 */
class PendingIdentityPacketForwarder internal constructor(
    private val observePendingIdentityPackets: ObservePendingIdentityPacketsUseCase,
    private val deletePendingIdentityPacket: DeletePendingIdentityPacketUseCase,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val findProtocolOutboxItem: FindProtocolOutboxItemUseCase,
    private val resendProtocolPacket: ResendProtocolPacketUseCase
) {
    private val logger = SparrowLog.withTag("PendingIdentityPacketForwarder")

    suspend fun run() {
        observePendingIdentityPackets().retryWithBackoff().collectUntilHandled { packets ->
            packets.map { packet -> forward(packet) }.all { it }
        }
    }

    private suspend fun forward(packet: PendingIdentityPacket): Boolean =
        safeSuspendCall(logFailure = false) {
            queue(packet)
            deletePendingIdentityPacket(packet.packetId).getOrThrow()
        }.onFailure { error ->
            logger.error(error) { "Identity packet ${packet.packetId.take(8)} could not be queued" }
        }.isSuccess

    private suspend fun queue(packet: PendingIdentityPacket) {
        val queued = findProtocolOutboxItem(packet.packetId).getOrThrow()
        if (queued != null) {
            if (packet.resendIfQueued) resendProtocolPacket(packet.packetId).getOrThrow()
            return
        }
        val encodedPacket = packet.encodedPacket ?: return
        enqueueProtocolPacket(packet.contactId, packet.packetId, encodedPacket).getOrThrow()
    }
}
