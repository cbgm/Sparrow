package com.cbgm.sparrow.feature.membership.domain.model

/** Either a finished [encodedPacket] or a [message] that orchestration still turns into a packet. */
class PendingGroupPacket(
    val packetId: String,
    val contactId: String,
    val encodedPacket: ByteArray?,
    val message: OutgoingGroupMessage?
)
