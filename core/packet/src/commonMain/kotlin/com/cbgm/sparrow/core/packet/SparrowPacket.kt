package com.cbgm.sparrow.core.packet

/** A packet on the wire; every module that owns packets registers them through [PacketSerializers]. */
interface SparrowPacket {
    /**
     * Unique identifier for deduplication, acknowledgements,
     * tracing and replay protection.
     */
    val packetId: String

    /**
     * Protocol schema version.
     */
    val version: Int
}
