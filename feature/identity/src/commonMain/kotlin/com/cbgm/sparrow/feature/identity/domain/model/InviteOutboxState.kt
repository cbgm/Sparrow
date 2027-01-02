package com.cbgm.sparrow.feature.identity.domain.model

import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus

/** Where the outgoing invite [packetId] stands in the outbox; [status] is null when the outbox has no such packet. */
data class InviteOutboxState(
    val packetId: String,
    val status: OutboxStatus?
)
