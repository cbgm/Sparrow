package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.packet.SparrowPacket

class DispatchingProtocolPacketHandler(
    private val handlers: List<TypedProtocolPacketHandler>
) : ProtocolPacketHandler {
    private val logger = SparrowLog.withTag("DispatchingProtocolPacketHandler")

    override suspend fun handle(
        context: IncomingPacketContext,
        packet: SparrowPacket
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val matchingHandler =
                handlers.firstOrNull { handler ->
                    handler.canHandle(packet = packet)
                } ?: error("No handler registered for " + packet::class.simpleName)

            logger.debug {
                "Handling protocol packet: " +
                    "type=${packet::class.simpleName}, " +
                    "packetId=${packet.packetId}, " +
                    "contactId=${context.contactId}"
            }

            matchingHandler
                .handle(
                    context = context,
                    packet = packet
                ).getOrThrow()

            logger.debug {
                "Protocol packet handled successfully: " +
                    "type=${packet::class.simpleName}, " +
                    "packetId=${packet.packetId}"
            }
        }.onFailure { error ->
            logger.error(error) {
                "Protocol packet handling failed: " +
                    "type=${packet::class.simpleName}, " +
                    "packetId=${packet.packetId}"
            }
        }
}
