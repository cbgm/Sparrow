package com.cbgm.sparrow.protocol.codec

import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.protocol.packet.SparrowPacket
import com.cbgm.sparrow.protocol.version.ProtocolVersion
import kotlinx.serialization.json.Json

class KotlinxPacketCodec(
    private val json: Json
) : PacketCodec {
    override fun encode(packet: SparrowPacket): Result<ByteArray> =
        safeCall(logFailure = false) {
            require(ProtocolVersion.isSupported(packet.version)) {
                "Unsupported protocol version: ${packet.version}"
            }

            json
                .encodeToString(
                    serializer = SparrowPacket.serializer(),
                    value = packet
                ).encodeToByteArray()
        }

    override fun decode(encodedPacket: ByteArray): Result<SparrowPacket> =
        safeCall(logFailure = false) {
            require(encodedPacket.isNotEmpty()) {
                "Encoded packet must not be empty"
            }

            val encodedText = encodedPacket.decodeToString(throwOnInvalidSequence = true)

            val packet =
                json.decodeFromString(
                    deserializer = SparrowPacket.serializer(),
                    string = encodedText
                )

            require(ProtocolVersion.isSupported(packet.version)) {
                "Unsupported protocol version: ${packet.version}"
            }

            packet
        }
}
