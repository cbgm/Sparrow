package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime

import com.cbgm.sparrow.core.packet.IncomingPacketContext
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.protocol.packet.CoverPacket

/** A contact's decoy ([DecoyEnvelopes]): nothing to do; its envelope is acknowledged like any other. */
class CoverPacketHandler : TypedProtocolPacketHandler {
    override fun canHandle(packet: SparrowPacket): Boolean = packet is CoverPacket

    override suspend fun handle(
        context: IncomingPacketContext,
        packet: SparrowPacket
    ): Result<Unit> = Result.success(Unit)
}
