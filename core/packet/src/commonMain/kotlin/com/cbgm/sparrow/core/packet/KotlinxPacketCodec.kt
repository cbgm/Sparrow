package com.cbgm.sparrow.core.packet

import com.cbgm.sparrow.core.util.result.safeCall
import kotlinx.serialization.PolymorphicSerializer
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
                    serializer = PolymorphicSerializer(SparrowPacket::class),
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
                    deserializer = PolymorphicSerializer(SparrowPacket::class),
                    string = encodedText
                )

            require(ProtocolVersion.isSupported(packet.version)) {
                "Unsupported protocol version: ${packet.version}"
            }

            packet
        }
}
