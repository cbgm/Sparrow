package com.cbgm.sparrow.protocol.packet

import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import kotlinx.serialization.Serializable

/** [MailboxDeliveryRoute] inside a [MailboxRoutePacket]. */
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

fun MailboxDeliveryRouteDto.toMailboxDeliveryRoute(): MailboxDeliveryRoute =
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

fun MailboxDeliveryRoute.toMailboxDeliveryRouteDto(): MailboxDeliveryRouteDto =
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
