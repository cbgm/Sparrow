package com.cbgm.sparrow.feature.membership.domain.model

/** A signed message Membership sends to one member; orchestration turns it into a packet. */
sealed interface OutgoingGroupMessage {
    val packetId: String
}
