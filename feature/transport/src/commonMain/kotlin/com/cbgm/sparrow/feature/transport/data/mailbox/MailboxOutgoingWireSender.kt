
package com.cbgm.sparrow.feature.transport.data.mailbox

import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.transport.data.routing.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.transport.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.transport.domain.repository.InvitationLetterRepository
import com.cbgm.sparrow.feature.transport.domain.repository.MailboxRepository
import com.cbgm.sparrow.protocol.mailbox.MailboxRouteRepository
import com.cbgm.sparrow.protocol.transport.OutgoingWireAcceptance
import com.cbgm.sparrow.protocol.transport.OutgoingWireSender

/**
 * Puts every packet into a mailbox of the recipient, through the circuit ([MailboxRepository] uses it), so no node learns
 * who writes to whom: into the recipient's mailbox for this device when its route is known, otherwise into the
 * recipient's invitation mailbox ([InvitationLetterRepository]). A mailbox that cannot be reached fails the send, and the outbox
 * retries it.
 */
internal class MailboxOutgoingWireSender(
    private val routingIdDataSource: RoutingIdLocalDataSource,
    private val mailboxRouteRepository: MailboxRouteRepository,
    private val mailboxRepository: MailboxRepository,
    private val invitationLetters: InvitationLetterRepository
) : OutgoingWireSender {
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
        runCatching {
            require(recipientAddress.isNotBlank()) { "Recipient address must not be blank" }
            require(encodedTransportPayload.isNotBlank()) { "Transport payload must not be blank" }

            // The sender is always identified by its device routing ID.
            // A phone alias is only used to locate the recipient's invitation mailbox.
            val senderRoutingId = routingIdDataSource.getLocalRoutingId().getOrThrow()
            val envelopeId = IdGenerator.generate()
            val createdAt = SystemClock.nowEpochMilliseconds()

            // By contact when it is known: the routing table holds only the phone alias, not the address messages to
            // a verified contact are sent to, so a lookup by that address would never find the route.
            val route =
                (
                    recipientContactId?.let { mailboxRouteRepository.remoteForContact(it) }
                        ?: mailboxRouteRepository.remoteForRecipientRoutingId(recipientAddress)
                )
                    .getOrThrow()
                    ?.takeIf { it.expiresAtEpochMilliseconds > createdAt }

            val expiresAt =
                when (route) {
                    // Without a mailbox route of the recipient (a first invitation, or before its route arrived), the
                    // packet goes into the recipient's invitation mailbox, through the circuit like any mailbox.
                    null ->
                        invitationLetters
                            .send(senderRoutingId, recipientAddress, encodedTransportPayload, envelopeId, createdAt)
                            .getOrThrow()
                            .also {
                                logger.debug {
                                    "Packet put into the recipient's invitation mailbox (no mailbox route of the recipient yet)"
                                }
                            }

                    else -> {
                        val envelope =
                            FederatedEnvelope(
                                envelopeId = envelopeId,
                                senderRoutingId = senderRoutingId,
                                recipientDeviceRoutingId = recipientAddress,
                                mailboxRoute = route,
                                encryptedPayload = encodedTransportPayload,
                                createdAtEpochMilliseconds = createdAt,
                                expiresAtEpochMilliseconds = minOf(
                                    createdAt + ENVELOPE_LIFETIME_MILLISECONDS,
                                    route.expiresAtEpochMilliseconds
                                )
                            )
                        mailboxRepository.deliver(envelope.withoutRoutingIds()).getOrThrow()
                        logger.debug { "Message put into the contact's mailbox" }
                        envelope.expiresAtEpochMilliseconds
                    }
                }

            OutgoingWireAcceptance(expiresAtEpochMilliseconds = expiresAt)
        }

    private companion object {
        const val ENVELOPE_LIFETIME_MILLISECONDS = 7L * 24L * 60L * 60L * 1_000L
    }
}
