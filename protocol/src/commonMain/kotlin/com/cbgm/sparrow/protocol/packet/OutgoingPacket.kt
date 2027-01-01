package com.cbgm.sparrow.protocol.packet

/** A signed [packet] that still has to be queued for [contactId]. */
data class OutgoingPacket(
    val contactId: String,
    val packet: SparrowPacket
)
