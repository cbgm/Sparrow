package com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase

import com.cbgm.sparrow.core.packet.PacketCodec
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase

/** Encodes [SparrowPacket]s and queues them under their packet ID; messaging only ever sees the bytes. */
class SendProtocolPacketUseCase(
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val packetCodec: PacketCodec
) {
    suspend operator fun invoke(contactId: String, packet: SparrowPacket): Result<ProtocolOutboxItem> =
        safeSuspendCall(logFailure = false) {
            enqueueProtocolPacket(contactId, packet.packetId, packetCodec.encode(packet).getOrThrow()).getOrThrow()
        }
}
