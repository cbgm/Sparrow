package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet

import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.packet.SparrowPacket

interface ProtocolPacketHandler {
    suspend fun handle(
        context: IncomingPacketContext,
        packet: SparrowPacket
    ): Result<Unit>
}
