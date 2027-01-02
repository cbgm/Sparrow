package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.repository

import com.cbgm.sparrow.core.packet.ChatMessagePacket
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.IncomingMessageContent

/** Reads the message parts of an incoming direct chat packet. */
interface IncomingDirectMessagePacketRepository {
    fun read(packet: ChatMessagePacket): IncomingMessageContent
}
