package com.cbgm.sparrow.feature.conversationorchestration.incoming.runtime

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.usecase.ReconcileContactTransportRoutingUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactIdByRoutingIdUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.routing.GroupRoutingResolver
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.error.IncomingPacketDeferredException
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.DeferredPacketWait
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.IncomingEnvelopeHandling
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.ParkedEnvelope
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.repository.ParkedEnvelopeRepository
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase.ReplayParkedEnvelopesUseCase
import com.cbgm.sparrow.feature.messaging.runtime.incoming.IncomingEnvelopeProcessingResult
import com.cbgm.sparrow.feature.messaging.runtime.incoming.IncomingEnvelopeProcessor
import com.cbgm.sparrow.protocol.handler.IncomingMessageHandler
import com.cbgm.sparrow.protocol.handler.IncomingMessageRejectedException
import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPairSource

/**
 * Processes envelopes of every transport (live, push store, mailboxes). An envelope whose packet arrived too
 * early ([IncomingPacketDeferredException]) is parked and acknowledged: a live envelope that is not
 * acknowledged is lost, a mailbox envelope would block its mailbox until it expires. After every envelope that
 * was handled, the parked envelopes whose wait it may have met are replayed through the same path. Replays run
 * here, outside every workflow, so they never wait for a workflow lock the triggering envelope still holds.
 */
@Suppress("LongParameterList")
internal class ParkingIncomingEnvelopeProcessor(
    private val resolveContactIdByRoutingId: ResolveContactIdByRoutingIdUseCase,
    private val groupRoutingResolver: GroupRoutingResolver,
    private val reconcileContactTransportRouting: ReconcileContactTransportRoutingUseCase,
    private val localEncryptionKeyPairSource: LocalEncryptionKeyPairSource,
    private val incomingMessageHandler: IncomingMessageHandler,
    private val parkedEnvelopes: ParkedEnvelopeRepository,
    private val replayParkedEnvelopes: ReplayParkedEnvelopesUseCase
) : IncomingEnvelopeProcessor {
    private val logger = SparrowLog.withTag("ParkingIncomingEnvelopeProcessor")

    override suspend fun process(
        envelopeId: String,
        senderRoutingId: String,
        encodedTransportPayload: String
    ): Result<IncomingEnvelopeProcessingResult> =
        safeSuspendCall {
            val handling = handle(envelopeId, senderRoutingId, encodedTransportPayload)
            if (handling == IncomingEnvelopeHandling.HANDLED) replayParked()
            when (handling) {
                IncomingEnvelopeHandling.HANDLED,
                IncomingEnvelopeHandling.DEFERRED -> IncomingEnvelopeProcessingResult.Processed
                IncomingEnvelopeHandling.REJECTED -> IncomingEnvelopeProcessingResult.Rejected
                IncomingEnvelopeHandling.UNKNOWN_SENDER -> IncomingEnvelopeProcessingResult.UnknownSender
            }
        }

    private suspend fun handle(
        envelopeId: String,
        senderRoutingId: String,
        encodedTransportPayload: String
    ): IncomingEnvelopeHandling {
        val contactId =
            resolveContactIdByRoutingId(senderRoutingId).getOrThrow()
                ?: groupRoutingResolver.resolveContactId(senderRoutingId)
                ?: return parkUntilSenderIsKnown(envelopeId, senderRoutingId, encodedTransportPayload)

        val keyPair =
            localEncryptionKeyPairSource
                .getEncryptionKeyPair()
                .getOrThrow()

        try {
            incomingMessageHandler.handle(
                contactId = contactId,
                encodedTransportPayload = encodedTransportPayload,
                localEncryptionPublicKey = keyPair.publicKey,
                localEncryptionPrivateKey = keyPair.privateKey
            )
        } catch (error: IncomingMessageRejectedException) {
            logger.warn {
                "Incoming envelope rejected permanently: envelopeId=$envelopeId, reason=${error.message}"
            }
            return IncomingEnvelopeHandling.REJECTED
        } catch (deferred: IncomingPacketDeferredException) {
            parkedEnvelopes.park(envelopeId, senderRoutingId, encodedTransportPayload, deferred.wait).getOrThrow()
            logger.info {
                "Incoming envelope parked: envelopeId=$envelopeId, waiting for ${deferred.wait.key}"
            }
            return IncomingEnvelopeHandling.DEFERRED
        }

        reconcileContactTransportRouting().onFailure { error ->
            logger.error(error) {
                "Contact routing reconciliation failed after envelope $envelopeId"
            }
        }

        logger.debug {
            "Incoming envelope stored: envelopeId=$envelopeId, contactId=$contactId"
        }

        return IncomingEnvelopeHandling.HANDLED
    }

    /**
     * A device routing ID no contact has: usually a partner who installed Sparrow anew and signs with new keys, whose
     * envelopes arrive before the user accepted those keys. Left in the mailbox, every wait would answer at once and the
     * envelope would expire unread; parked, it is processed once the contact has those keys (or expires after the
     * parking retention). A phone alias is never unknown: an unknown alias becomes an invitation sender.
     */
    private suspend fun parkUntilSenderIsKnown(
        envelopeId: String,
        senderRoutingId: String,
        encodedTransportPayload: String
    ): IncomingEnvelopeHandling {
        if (!senderRoutingId.startsWith(DEVICE_ROUTING_ID_PREFIX)) {
            logger.warn { "Incoming envelope $envelopeId ignored: its sender $senderRoutingId is no device" }
            return IncomingEnvelopeHandling.UNKNOWN_SENDER
        }
        val wait = DeferredPacketWait.KnownSender(senderRoutingId)
        parkedEnvelopes.park(envelopeId, senderRoutingId, encodedTransportPayload, wait).getOrThrow()
        logger.info { "Incoming envelope $envelopeId parked until its sender ${senderRoutingId.take(18)}… is a known contact" }
        return IncomingEnvelopeHandling.DEFERRED
    }

    /** The triggering envelope is already handled; a failing replay only delays the parked ones. */
    private suspend fun replayParked() {
        replayParkedEnvelopes { parked: ParkedEnvelope ->
            handle(parked.envelopeId, parked.senderRoutingId, parked.encodedTransportPayload)
        }.onFailure { error ->
            logger.error(error) { "Parked envelopes could not be replayed" }
        }
    }

    private companion object {
        const val DEVICE_ROUTING_ID_PREFIX = "scrouting1_"
    }
}
