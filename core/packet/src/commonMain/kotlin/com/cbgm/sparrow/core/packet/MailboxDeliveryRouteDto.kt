package com.cbgm.sparrow.core.packet

import kotlinx.serialization.Serializable

/** A mailbox delivery route inside a [MailboxRoutePacket]. */
@Serializable
class MailboxDeliveryRouteDto(
    val routeId: String,
    val nodeId: String,
    val nodeEndpoint: String,
    val mailboxId: String,
    val sendCapability: String,
    val sequence: Long,
    val expiresAtEpochMilliseconds: Long,
    val identitySignature: ByteArray
)
