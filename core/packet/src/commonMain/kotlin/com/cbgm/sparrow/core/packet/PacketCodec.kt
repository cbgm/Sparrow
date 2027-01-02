package com.cbgm.sparrow.core.packet

interface PacketCodec {
    fun encode(packet: SparrowPacket): Result<ByteArray>

    fun decode(encodedPacket: ByteArray): Result<SparrowPacket>
}
