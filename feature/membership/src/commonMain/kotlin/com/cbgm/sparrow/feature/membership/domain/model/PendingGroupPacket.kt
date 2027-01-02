package com.cbgm.sparrow.feature.membership.domain.model

class PendingGroupPacket(
    val packetId: String,
    val contactId: String,
    val encodedPacket: ByteArray
)
