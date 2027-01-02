package com.cbgm.sparrow.feature.conversationorchestration.delivery.data.mapper

import com.cbgm.sparrow.core.packet.MailboxDeliveryRouteDto
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute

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
