package com.cbgm.sparrow.protocol.codec

import com.cbgm.sparrow.core.packet.KotlinxPacketCodec
import com.cbgm.sparrow.core.packet.PacketCodec
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.core.packet.createPacketJson
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase

private val packetCodec: PacketCodec = KotlinxPacketCodec(createPacketJson(listOf(ProtocolPacketSerializers)))

/** Encodes [packet] and adds it to the outbox under its packet ID; messaging only ever sees the bytes. */
suspend operator fun EnqueueProtocolPacketUseCase.invoke(
    contactId: String,
    packet: SparrowPacket
): Result<ProtocolOutboxItem> =
    safeSuspendCall(logFailure = false) {
        invoke(contactId, packet.packetId, packetCodec.encode(packet).getOrThrow()).getOrThrow()
    }
