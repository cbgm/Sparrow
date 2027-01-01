package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox

import com.cbgm.sparrow.core.crypto.transport.TransportPayloadCodec
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetContactUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.decoy.DecoyEnvelopes
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.StaleMailboxRouteFilter
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePendingRemoteIdentityChangesUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.OutgoingWireAcceptance
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxDeliveryStateListener
import com.cbgm.sparrow.feature.messaging.domain.usecase.SendEncodedTransportUseCase
import com.cbgm.sparrow.protocol.codec.PacketCodec
import kotlinx.coroutines.flow.first

class OutgoingPacketSender(
    private val getContact: GetContactUseCase,
    private val transportPayloadFactory: OutgoingTransportPayloadFactory,
    private val transportPayloadCodec: TransportPayloadCodec,
    private val packetCodec: PacketCodec,
    private val recipientRoutingResolver: OutgoingRecipientRoutingResolver,
    private val sendEncodedTransport: SendEncodedTransportUseCase,
    private val deliveryStateListener: OutboxDeliveryStateListener,
    private val observePendingRemoteIdentityChanges: ObservePendingRemoteIdentityChangesUseCase,
    private val decoyEnvelopes: DecoyEnvelopes,
    private val staleMailboxRoutes: StaleMailboxRouteFilter
) {
    suspend fun send(item: ProtocolOutboxItem): Result<OutgoingWireAcceptance> =
        safeSuspendCall(logFailure = false) {
            val contact =
                getContact(item.contactId).getOrThrow()
                    ?: error("Outbox contact was not found")
            val packet = packetCodec.decode(item.encodedPacket).getOrThrow()
            // Existing outbox packets can predate an incoming identity-change
            // request. Check again AT THE TRANSPORT BOUNDARY so queued text,
            // reactions, receipts, edits and deletions cannot be prepared/sent
            // using the old trust state during independent identity review.
            // Fresh signed invitations remain possible; never auto-accept keys.
            if (blocksDirectPacketDuringIdentityReview(packet::class)) {
                check(observePendingRemoteIdentityChanges().first().none { it.peerId == item.contactId }) {
                    "Direct packet is blocked pending recipient identity verification"
                }
            }
            val transportPayload =
                transportPayloadFactory
                    .create(item.encodedPacket, packet, contact)
                    .getOrThrow()
            val encodedTransportPayload = transportPayloadCodec.encode(transportPayload)

            deliveryStateListener
                .onPrepared(
                    packetId = item.packetId,
                    encodedTransportPayload = encodedTransportPayload,
                    transportMode = transportPayload.mode.name
                ).getOrThrow()

            val recipientRoutingId = recipientRoutingResolver.resolve(item.contactId, packet)
            staleMailboxRoutes.forgetStaleRoute(item.contactId)
            // Decoys start together with the real envelope, so neither comes first.
            decoyEnvelopes.depositAlongside(decoyEnvelopes.prepare(item.contactId))
            sendEncodedTransport(recipientRoutingId, encodedTransportPayload, recipientContactId = item.contactId)
                .getOrElse { error ->
                    // Only a failure at the actual wire-send stage is retryable.
                    // Key lookup, encryption and routing-resolution errors must
                    // never be converted into automatic transport retries.
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    throw RetryableWireDeliveryException(error)
                }
        }
}
