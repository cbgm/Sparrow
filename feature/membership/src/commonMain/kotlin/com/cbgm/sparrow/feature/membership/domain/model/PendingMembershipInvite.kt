package com.cbgm.sparrow.feature.membership.domain.model

/**
 * A staged owner handshake whose invite was saved under [packetId]. [isWaitingForOutbox] is true while the invite
 * has not reached the outbox yet.
 */
data class PendingMembershipInvite(
    val handshake: StartedMembershipHandshake,
    val packetId: String,
    val isWaitingForOutbox: Boolean
)
