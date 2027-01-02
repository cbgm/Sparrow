package com.cbgm.sparrow.feature.identity.domain.model

/** Without [encodedPacket] the packet is only sent again when it is already queued. */
class PendingIdentityPacket(
    val packetId: String,
    val contactId: String,
    val encodedPacket: ByteArray?,
    val resendIfQueued: Boolean
)
