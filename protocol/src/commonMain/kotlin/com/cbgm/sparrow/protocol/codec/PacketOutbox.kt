package com.cbgm.sparrow.protocol.codec

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.packet.OutgoingPacket
import com.cbgm.sparrow.protocol.packet.SparrowPacket

private val packetCodec: PacketCodec = KotlinxPacketCodec(createProtocolJson())

/** Encodes [packet] and adds it to the outbox under its packet ID; messaging only ever sees the bytes. */
suspend operator fun EnqueueProtocolPacketUseCase.invoke(
    contactId: String,
    packet: SparrowPacket
): Result<ProtocolOutboxItem> =
    safeSuspendCall(logFailure = false) {
        invoke(contactId, packet.packetId, packetCodec.encode(packet).getOrThrow()).getOrThrow()
    }

suspend operator fun EnqueueProtocolPacketUseCase.invoke(outgoingPacket: OutgoingPacket): Result<ProtocolOutboxItem> =
    invoke(outgoingPacket.contactId, outgoingPacket.packet)
