package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.protocol.packet.GroupInvitePacket

/** A staged owner handshake whose signed [packet] still has to be queued for the peer. */
data class MembershipInvite(
    val handshake: StartedMembershipHandshake,
    val packet: GroupInvitePacket
)

/** A staged owner handshake whose invite was queued before under [packetId]. */
data class PendingMembershipInvite(
    val handshake: StartedMembershipHandshake,
    val packetId: String
)
