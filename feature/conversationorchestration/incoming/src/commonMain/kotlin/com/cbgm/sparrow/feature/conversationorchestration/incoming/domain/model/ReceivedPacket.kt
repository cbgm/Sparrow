package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model

import com.cbgm.sparrow.core.packet.IncomingPacketContext
import com.cbgm.sparrow.core.packet.SparrowPacket

/** A decoded packet together with the sender and transport it arrived with. */
data class ReceivedPacket(
    val context: IncomingPacketContext,
    val packet: SparrowPacket
)
