package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet

import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.packet.SparrowPacket

/** Handles concrete packet types; [DispatchingProtocolPacketHandler] picks the first that can. */
interface TypedProtocolPacketHandler {
    fun canHandle(packet: SparrowPacket): Boolean

    suspend fun handle(
        context: IncomingPacketContext,
        packet: SparrowPacket
    ): Result<Unit>
}
