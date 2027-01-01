package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetMailboxRouteSigningPublicKeyUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet.TypedProtocolPacketHandler
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.usecase.SaveContactMailboxRouteUseCase
import com.cbgm.sparrow.feature.messaging.runtime.mailbox.MailboxRoutePayloadEncoder
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.packet.MailboxRoutePacket
import com.cbgm.sparrow.protocol.packet.SparrowPacket
import com.cbgm.sparrow.protocol.packet.toMailboxDeliveryRoute

class MailboxRoutePacketHandler(
    private val getRouteSigningPublicKey: GetMailboxRouteSigningPublicKeyUseCase,
    private val saveContactMailboxRoute: SaveContactMailboxRouteUseCase,
    private val signatureCrypto: DetachedSignatureCrypto,
    private val payloadEncoder: MailboxRoutePayloadEncoder
) : TypedProtocolPacketHandler {
    private val logger = SparrowLog.withTag("MailboxRoutePacketHandler")

    override fun canHandle(packet: SparrowPacket): Boolean = packet is MailboxRoutePacket

    override suspend fun handle(
        context: IncomingPacketContext,
        packet: SparrowPacket
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val route = (packet as MailboxRoutePacket).deliveryRoute.toMailboxDeliveryRoute()
            validateRoute(route)
            val signingPublicKey =
                getRouteSigningPublicKey(context.contactId).getOrThrow()
                    ?: error("Contact identity is unavailable or the handshake is incomplete")
            signatureCrypto
                .verify(
                    payload = payloadEncoder.encode(route.copy(identitySignature = byteArrayOf())),
                    signingPublicKey = signingPublicKey,
                    signature = route.identitySignature
                ).getOrThrow()
            saveContactMailboxRoute(context.contactId, route).getOrThrow()
            logger.info { "Mailbox route of contact ${context.contactId} saved; messages to them now go into their mailbox" }
        }

    private fun validateRoute(
        route: MailboxDeliveryRoute
    ) {
        require(route.routeId.isNotBlank() && route.nodeId.isNotBlank()) {
            "Mailbox route identity is invalid"
        }
        require(route.mailboxId.isNotBlank() && route.sendCapability.isNotBlank()) {
            "Mailbox capability is invalid"
        }
        require(route.nodeEndpoint.startsWith("https://") || route.nodeEndpoint.startsWith("http://")) {
            "Mailbox endpoint must use HTTP(S)"
        }
        require(route.sequence >= 0L) { "Mailbox route sequence is invalid" }
        require(route.expiresAtEpochMilliseconds > SystemClock.nowEpochMilliseconds()) {
            "Mailbox route has expired"
        }
        require(route.identitySignature.isNotEmpty()) { "Mailbox route is unsigned" }
    }
}
