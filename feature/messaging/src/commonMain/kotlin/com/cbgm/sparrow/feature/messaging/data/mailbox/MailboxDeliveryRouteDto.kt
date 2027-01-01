package com.cbgm.sparrow.feature.messaging.data.mailbox

import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import kotlinx.serialization.Serializable

/** [MailboxDeliveryRoute] as the nodes, the Control Plane and this device's stores write it. */
@Serializable
internal class MailboxDeliveryRouteDto(
    val routeId: String,
    val nodeId: String,
    val nodeEndpoint: String,
    val mailboxId: String,
    val sendCapability: String,
    val sequence: Long,
    val expiresAtEpochMilliseconds: Long,
    val identitySignature: ByteArray
)

internal fun MailboxDeliveryRouteDto.toMailboxDeliveryRoute(): MailboxDeliveryRoute =
    MailboxDeliveryRoute(
        routeId = routeId,
        nodeId = nodeId,
        nodeEndpoint = nodeEndpoint,
        mailboxId = mailboxId,
        sendCapability = sendCapability,
        sequence = sequence,
        expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
        identitySignature = identitySignature
    )

internal fun MailboxDeliveryRoute.toMailboxDeliveryRouteDto(): MailboxDeliveryRouteDto =
    MailboxDeliveryRouteDto(
        routeId = routeId,
        nodeId = nodeId,
        nodeEndpoint = nodeEndpoint,
        mailboxId = mailboxId,
        sendCapability = sendCapability,
        sequence = sequence,
        expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
        identitySignature = identitySignature
    )
