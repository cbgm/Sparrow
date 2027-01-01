package com.cbgm.sparrow.feature.messaging.runtime.mailbox

import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute

class MailboxRoutePayloadEncoder {
    fun encode(route: MailboxDeliveryRoute): ByteArray =
        listOf(
            route.routeId,
            route.nodeId,
            route.nodeEndpoint,
            route.mailboxId,
            route.sendCapability,
            route.sequence.toString(),
            route.expiresAtEpochMilliseconds.toString()
        ).joinToString(separator = "\u001f").encodeToByteArray()
}
