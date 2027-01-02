package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime

import com.cbgm.sparrow.core.packet.IncomingPacketContext
import com.cbgm.sparrow.core.packet.SparrowPacket

interface ProtocolPacketHandler {
    suspend fun handle(
        context: IncomingPacketContext,
        packet: SparrowPacket
    ): Result<Unit>
}
