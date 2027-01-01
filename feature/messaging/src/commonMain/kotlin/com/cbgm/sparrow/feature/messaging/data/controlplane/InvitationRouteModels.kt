package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxCreationWorkDto
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxDeliveryRouteDto
import kotlinx.serialization.Serializable

/**
 * This device's invitation mailbox and its encryption key (same wire format as `InvitationRoute` in
 * `:server:protocol`). It goes into the alias claims; senders that have no mailbox route of this device yet put their
 * packets there, sealed for [encryptionPublicKey].
 */
@Serializable
internal class InvitationRouteDto(
    val route: MailboxDeliveryRouteDto,
    val encryptionPublicKey: ByteArray
)

/** `POST /v1/invitation-routes`: [routingId] is a phone alias or a device routing ID. */
@Serializable
internal class InvitationRouteLookupDto(
    val routingId: String,
    val work: MailboxCreationWorkDto
)

/** The device ([ownerRoutingId]; for a phone alias the device holding it) and its [invitationRoute]. */
@Serializable
internal class InvitationRouteResultDto(
    val ownerRoutingId: String,
    val invitationRoute: InvitationRouteDto
)
