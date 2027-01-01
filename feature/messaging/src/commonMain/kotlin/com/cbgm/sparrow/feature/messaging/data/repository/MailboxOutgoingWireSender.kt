package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationLetterDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.PhoneAliasBindingLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.model.OutgoingWireAcceptance
import com.cbgm.sparrow.feature.messaging.domain.repository.OutgoingWireRepository
import kotlinx.coroutines.TimeoutCancellationException

/**
 * Puts every packet into a mailbox of the recipient, through the circuit (`MailboxRepository` uses it), so no node learns
 * who writes to whom: into the recipient's mailbox for this device when its route is known, otherwise into the
 * recipient's invitation mailbox ([InvitationLetterDataSource]). A route whose node is not in the current signed node
 * directory (the recipient's mailbox stayed on a network this device left, or the node is gone) is not used: the packet goes
 * into the invitation mailbox the recipient registered on the current network. A mailbox that cannot be reached fails the
 * send, and the outbox retries it.
 */
internal class MailboxOutgoingWireSender(
    private val routingIdDataSource: RoutingIdLocalDataSource,
    private val transportConfigDto: TransportConfigDto,
    private val mailboxRoutes: MailboxRouteLocalDataSource,
    private val mailboxDataSource: MailboxRemoteDataSource,
    private val invitationLetters: InvitationLetterDataSource,
    private val phoneAliasBindingLocalDataSource: PhoneAliasBindingLocalDataSource,
    private val nodeEndpoints: NodeEndpointRemoteDataSource
) : OutgoingWireRepository {
    private val logger = SparrowLog.withTag("MailboxOutgoingWireSender")

    override suspend fun send(
        recipientAddress: String,
        encodedTransportPayload: String
    ): Result<Unit> =
        sendWithAcceptance(recipientAddress, encodedTransportPayload, recipientContactId = null).map { }

    override suspend fun sendWithAcceptance(
        recipientAddress: String,
        encodedTransportPayload: String,
        recipientContactId: String?
    ): Result<OutgoingWireAcceptance> =
        safeSuspendCall(logFailure = false) {
            require(recipientAddress.isNotBlank()) { "Recipient address must not be blank" }
            require(encodedTransportPayload.isNotBlank()) { "Transport payload must not be blank" }

            val senderRoutingId = senderRoutingId(recipientAddress)
            val envelopeId = IdGenerator.generate()
            val createdAt = SystemClock.nowEpochMilliseconds()
            // Invitations and their answers (addressed to a phone alias) always go into the invitation mailbox of the
            // device the alias belongs to NOW: a contact who installed Sparrow anew no longer reads the mailbox its old
            // installation gave us, so an invitation put there would never arrive.
            // Otherwise by contact when it is known: the routing table holds only the phone alias, not the address
            // messages to a verified contact are sent to, so a lookup by that address would never find the route.
            val route =
                if (recipientAddress.startsWith(BOOTSTRAP_ROUTING_ID_PREFIX)) {
                    null
                } else {
                    (recipientContactId?.let { mailboxRoutes.remoteForContact(it) } ?: mailboxRoutes.remoteForRecipientRoutingId(recipientAddress))
                        .getOrThrow()
                        ?.takeIf { it.expiresAtEpochMilliseconds > createdAt }
                        ?.takeIf { it.isOnCurrentNetwork() }
                }

            val expiresAt =
                when (route) {
                    // An invitation, or no mailbox route of the recipient (before its route arrived): the packet goes
                    // into the recipient's invitation mailbox, through the circuit like any mailbox.
                    null ->
                        invitationLetters
                            .send(senderRoutingId, recipientAddress, encodedTransportPayload, envelopeId, createdAt)
                            .getOrThrow()
                            .also { logger.debug { "Packet put into the recipient's invitation mailbox (no mailbox route of the recipient yet)" } }

                    else -> {
                        val envelope =
                            FederatedEnvelope(
                                envelopeId = envelopeId,
                                senderRoutingId = senderRoutingId,
                                recipientDeviceRoutingId = recipientAddress,
                                mailboxRoute = route,
                                encryptedPayload = encodedTransportPayload,
                                createdAtEpochMilliseconds = createdAt,
                                expiresAtEpochMilliseconds = minOf(createdAt + ENVELOPE_LIFETIME_MILLISECONDS, route.expiresAtEpochMilliseconds)
                            )
                        mailboxDataSource.deliver(envelope.withoutRoutingIds()).getOrThrow()
                        logger.debug { "Message put into the contact's mailbox" }
                        envelope.expiresAtEpochMilliseconds
                    }
                }

            OutgoingWireAcceptance(expiresAtEpochMilliseconds = expiresAt)
        }

    /**
     * Whether the route's node is in the signed node directory this device uses now. Without a directory (offline) the
     * route is kept: an unreachable node is not a left one.
     */
    private suspend fun MailboxDeliveryRoute.isOnCurrentNetwork(): Boolean {
        val nodes = nodeEndpoints.resolveCached(routingIdDataSource.getLocalRoutingId().getOrThrow()).getOrNull() ?: return true
        return nodes.any { node -> node.nodeId == nodeId }.also { onNetwork ->
            if (!onNetwork) logger.info { "The recipient's mailbox is on a node outside the current network; using its invitation mailbox" }
        }
    }

    /** A first invitation to a phone alias names the own phone alias, once a Control Plane bound it to this device. */
    private suspend fun senderRoutingId(recipientAddress: String): String {
        if (!recipientAddress.startsWith(BOOTSTRAP_ROUTING_ID_PREFIX)) return routingIdDataSource.getLocalRoutingId().getOrThrow()
        val alias = routingIdDataSource.getLocalBootstrapRoutingId().getOrThrow()
        try {
            phoneAliasBindingLocalDataSource.awaitBound(alias, transportConfigDto.acknowledgementTimeoutMilliseconds)
        } catch (timeout: TimeoutCancellationException) {
            logger.warn { "First invite not sent: own phone number is not bound at any Control Plane" }
            throw IllegalStateException("Own phone number is not bound at any Control Plane yet", timeout)
        }
        return alias
    }

    private companion object {
        const val ENVELOPE_LIFETIME_MILLISECONDS = 7L * 24L * 60L * 60L * 1_000L
        const val BOOTSTRAP_ROUTING_ID_PREFIX = "scphone1_"
    }
}
