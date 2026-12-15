package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox

import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactTransportRoutingIdUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource.MailboxSyncStateDataSource
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxPendingSynchronizerTest.Companion.LETTER
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxPendingSynchronizerTest.Companion.SPOOFED_LETTER
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxPendingSynchronizerTest.Companion.UNCHECKED_LETTER
import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.InvalidInvitationLetterException
import com.cbgm.sparrow.feature.messaging.domain.model.InvitationLetterContent
import com.cbgm.sparrow.feature.messaging.domain.model.InvitationMailbox
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationLetterRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationMailboxRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.AcknowledgeMailboxEnvelopeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteRetiringMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetPendingMailboxEnvelopesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetReceivingInvitationMailboxesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetReceivingMailboxCredentialsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetRetiringMailboxCredentialsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.OpenInvitationLetterUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.WaitForMailboxEnvelopesUseCase
import com.cbgm.sparrow.feature.messaging.runtime.incoming.IncomingEnvelopeProcessingResult
import com.cbgm.sparrow.feature.messaging.runtime.incoming.IncomingEnvelopeProcessor
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class MailboxPendingSynchronizerTest {
    @Test
    fun failingEnvelopeOrMailboxDoesNotStopTheOthers() =
        runTest {
            val mailboxRepository =
                FakeMailboxRepository(
                    pending =
                        mapOf(
                            UNREACHABLE to null,
                            REACHABLE to listOf(envelope(FAILING), envelope(PROCESSED), envelope(REJECTED))
                        )
                )
            val routes = FakeMailboxRouteRepository(listOf(credential(UNREACHABLE), credential(REACHABLE)))
            val synchronizer =
                MailboxPendingSynchronizer(
                    getPendingMailboxEnvelopes = GetPendingMailboxEnvelopesUseCase(mailboxRepository),
                    acknowledgeMailboxEnvelope = AcknowledgeMailboxEnvelopeUseCase(mailboxRepository),
                    getRetiringMailboxCredentials = GetRetiringMailboxCredentialsUseCase(routes),
                    getReceivingMailboxCredentials = GetReceivingMailboxCredentialsUseCase(routes),
                    deleteRetiringMailboxCredential = DeleteRetiringMailboxCredentialUseCase(routes),
                    incomingEnvelopeProcessor = FakeProcessor,
                    resolveContactRoutingId = ResolveContactTransportRoutingIdUseCase(FakeContactTransport()),
                    getReceivingInvitationMailboxes = GetReceivingInvitationMailboxesUseCase(invitationMailbox()),
                    openInvitationLetter = OpenInvitationLetterUseCase(FakeLetters),
                    syncState = MailboxSyncStateDataSource()
                )

            assertEquals(1, synchronizer.synchronize().getOrThrow())
            // The failing envelope stays in its mailbox for the next sync; the rejected one is dropped.
            assertEquals(listOf(PROCESSED, REJECTED), mailboxRepository.acknowledged)
        }

    @Test
    fun retiringMailboxIsStillSynchronizedUntilItIsRevoked() =
        runTest {
            val mailboxRepository =
                FakeMailboxRepository(
                    pending = mapOf(REACHABLE to emptyList(), RETIRING to listOf(envelope(PROCESSED)))
                )
            val routes =
                FakeMailboxRouteRepository(
                    credentials = listOf(credential(REACHABLE)),
                    retiring = listOf(credential(RETIRING), credential(REVOKING).copy(revocationPending = true))
                )
            val synchronizer =
                MailboxPendingSynchronizer(
                    getPendingMailboxEnvelopes = GetPendingMailboxEnvelopesUseCase(mailboxRepository),
                    acknowledgeMailboxEnvelope = AcknowledgeMailboxEnvelopeUseCase(mailboxRepository),
                    getRetiringMailboxCredentials = GetRetiringMailboxCredentialsUseCase(routes),
                    getReceivingMailboxCredentials = GetReceivingMailboxCredentialsUseCase(routes),
                    deleteRetiringMailboxCredential = DeleteRetiringMailboxCredentialUseCase(routes),
                    incomingEnvelopeProcessor = FakeProcessor,
                    resolveContactRoutingId = ResolveContactTransportRoutingIdUseCase(FakeContactTransport()),
                    getReceivingInvitationMailboxes = GetReceivingInvitationMailboxesUseCase(invitationMailbox()),
                    openInvitationLetter = OpenInvitationLetterUseCase(FakeLetters),
                    syncState = MailboxSyncStateDataSource()
                )

            assertEquals(1, synchronizer.synchronize().getOrThrow())
            assertEquals(listOf(PROCESSED), mailboxRepository.acknowledged)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun envelopesAreFetchedAsTheyArriveAndOnlyFromTheMailboxesThatGotSome() =
        runTest {
            val mailboxRepository =
                FakeMailboxRepository(
                    pending = mapOf(UNREACHABLE to null, REACHABLE to listOf(envelope(PROCESSED))),
                    readyOnce = setOf("mailbox-$REACHABLE")
                )
            val routes = FakeMailboxRouteRepository(listOf(credential(UNREACHABLE), credential(REACHABLE)))
            val synchronizer =
                MailboxPendingSynchronizer(
                    AcknowledgeMailboxEnvelopeUseCase(mailboxRepository),
                    GetPendingMailboxEnvelopesUseCase(mailboxRepository),
                    GetRetiringMailboxCredentialsUseCase(routes),
                    GetReceivingMailboxCredentialsUseCase(routes),
                    DeleteRetiringMailboxCredentialUseCase(routes),
                    FakeProcessor,
                    ResolveContactTransportRoutingIdUseCase(FakeContactTransport()),
                    GetReceivingInvitationMailboxesUseCase(invitationMailbox()),
                    OpenInvitationLetterUseCase(FakeLetters),
                    MailboxSyncStateDataSource()
                )
            val listener = MailboxArrivalListener(WaitForMailboxEnvelopesUseCase(mailboxRepository), GetReceivingMailboxCredentialsUseCase(routes), synchronizer, GetReceivingInvitationMailboxesUseCase(invitationMailbox()))

            val listening = backgroundScope.launch { listener.listen() }
            advanceTimeBy(20_000.milliseconds)

            assertEquals(listOf(REACHABLE), mailboxRepository.fetched)
            assertEquals(listOf(PROCESSED), mailboxRepository.acknowledged)
            listening.cancel()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aNodeThatDoesNotAnswerNeverHoldsBackEnvelopesAtAnotherNode() =
        runTest {
            val mailboxRepository =
                FakeMailboxRepository(
                    pending = mapOf(REACHABLE to listOf(envelope(PROCESSED))),
                    readyOnce = setOf("mailbox-$REACHABLE"),
                    silentNodes = setOf("http://silent")
                )
            val routes = FakeMailboxRouteRepository(listOf(credential(UNREACHABLE, "http://silent"), credential(REACHABLE)))
            val synchronizer =
                MailboxPendingSynchronizer(
                    AcknowledgeMailboxEnvelopeUseCase(mailboxRepository),
                    GetPendingMailboxEnvelopesUseCase(mailboxRepository),
                    GetRetiringMailboxCredentialsUseCase(routes),
                    GetReceivingMailboxCredentialsUseCase(routes),
                    DeleteRetiringMailboxCredentialUseCase(routes),
                    FakeProcessor,
                    ResolveContactTransportRoutingIdUseCase(FakeContactTransport()),
                    GetReceivingInvitationMailboxesUseCase(invitationMailbox()),
                    OpenInvitationLetterUseCase(FakeLetters),
                    MailboxSyncStateDataSource()
                )
            val listener = MailboxArrivalListener(WaitForMailboxEnvelopesUseCase(mailboxRepository), GetReceivingMailboxCredentialsUseCase(routes), synchronizer, GetReceivingInvitationMailboxesUseCase(invitationMailbox()))

            val listening = backgroundScope.launch { listener.listen() }
            advanceTimeBy(1_000.milliseconds)

            assertEquals(listOf(PROCESSED), mailboxRepository.acknowledged)
            listening.cancel()
        }

    @Test
    fun theSenderIsTheMailboxesContactWhateverTheEnvelopeNames() =
        runTest {
            val mailboxRepository =
                FakeMailboxRepository(
                    pending = mapOf(REACHABLE to listOf(envelope(PROCESSED).copy(senderRoutingId = "someone-else"), envelope("hidden").withoutRoutingIds()))
                )
            val routes = FakeMailboxRouteRepository(listOf(credential(REACHABLE)))
            val synchronizer =
                MailboxPendingSynchronizer(
                    getPendingMailboxEnvelopes = GetPendingMailboxEnvelopesUseCase(mailboxRepository),
                    acknowledgeMailboxEnvelope = AcknowledgeMailboxEnvelopeUseCase(mailboxRepository),
                    getRetiringMailboxCredentials = GetRetiringMailboxCredentialsUseCase(routes),
                    getReceivingMailboxCredentials = GetReceivingMailboxCredentialsUseCase(routes),
                    deleteRetiringMailboxCredential = DeleteRetiringMailboxCredentialUseCase(routes),
                    incomingEnvelopeProcessor = FakeProcessor,
                    resolveContactRoutingId = ResolveContactTransportRoutingIdUseCase(FakeContactTransport()),
                    getReceivingInvitationMailboxes = GetReceivingInvitationMailboxesUseCase(invitationMailbox()),
                    openInvitationLetter = OpenInvitationLetterUseCase(FakeLetters),
                    syncState = MailboxSyncStateDataSource()
                )
            FakeProcessor.senders.clear()

            assertEquals(2, synchronizer.synchronize().getOrThrow())
            assertEquals(listOf("routing-$REACHABLE", "routing-$REACHABLE"), FakeProcessor.senders)
        }

    @Test
    fun aProvenLetterFromTheInvitationMailboxIsProcessedAsItsSender() =
        runTest {
            val mailboxRepository = FakeMailboxRepository(pending = mapOf(InvitationMailbox.CONTACT_ID to listOf(envelope(LETTER))))
            FakeProcessor.senders.clear()

            assertEquals(1, synchronizer(mailboxRepository, invitations = listOf(credential(InvitationMailbox.CONTACT_ID))).synchronize().getOrThrow())
            assertEquals(listOf("scphone1_alice"), FakeProcessor.senders)
            assertEquals(listOf(LETTER), mailboxRepository.acknowledged)
        }

    @Test
    fun aLetterThatCanNeverBeAcceptedIsDroppedAndOneThatCannotBeCheckedYetStays() =
        runTest {
            val mailboxRepository =
                FakeMailboxRepository(pending = mapOf(InvitationMailbox.CONTACT_ID to listOf(envelope(SPOOFED_LETTER), envelope(UNCHECKED_LETTER))))
            FakeProcessor.senders.clear()

            assertEquals(0, synchronizer(mailboxRepository, invitations = listOf(credential(InvitationMailbox.CONTACT_ID))).synchronize().getOrThrow())
            assertEquals(emptyList(), FakeProcessor.senders)
            assertEquals(listOf(SPOOFED_LETTER), mailboxRepository.acknowledged)
        }

    private fun synchronizer(
        mailboxRepository: FakeMailboxRepository,
        invitations: List<LocalMailboxCredential>
    ): MailboxPendingSynchronizer {
        val routes = FakeMailboxRouteRepository(emptyList())
        return MailboxPendingSynchronizer(
            getPendingMailboxEnvelopes = GetPendingMailboxEnvelopesUseCase(mailboxRepository),
            acknowledgeMailboxEnvelope = AcknowledgeMailboxEnvelopeUseCase(mailboxRepository),
            getRetiringMailboxCredentials = GetRetiringMailboxCredentialsUseCase(routes),
            getReceivingMailboxCredentials = GetReceivingMailboxCredentialsUseCase(routes),
            deleteRetiringMailboxCredential = DeleteRetiringMailboxCredentialUseCase(routes),
            incomingEnvelopeProcessor = FakeProcessor,
            resolveContactRoutingId = ResolveContactTransportRoutingIdUseCase(FakeContactTransport()),
            getReceivingInvitationMailboxes = GetReceivingInvitationMailboxesUseCase(invitationMailbox(invitations)),
            openInvitationLetter = OpenInvitationLetterUseCase(FakeLetters),
            syncState = MailboxSyncStateDataSource()
        )
    }

    /** Holds [invitations]; no node is asked. */
    private fun invitationMailbox(invitations: List<LocalMailboxCredential> = emptyList()) =
        object : InvitationMailboxRepository {
            override suspend fun current(): Result<LocalMailboxCredential> = error("Not used")

            override suspend fun receiving(): Result<List<LocalMailboxCredential>> = Result.success(invitations)
        }

    /** The sender of [LETTER] is proven, [SPOOFED_LETTER] claims a number that is not its own, [UNCHECKED_LETTER] cannot be checked now. */
    private object FakeLetters : InvitationLetterRepository {
        override suspend fun send(
            senderRoutingId: String,
            recipientRoutingId: String,
            payload: String,
            envelopeId: String,
            createdAtEpochMilliseconds: Long
        ): Result<Long> = error("Not used")

        override suspend fun open(envelope: FederatedEnvelope): Result<InvitationLetterContent> =
            when (envelope.envelopeId) {
                LETTER -> Result.success(InvitationLetterContent("scphone1_alice", "invite"))
                SPOOFED_LETTER -> Result.failure(InvalidInvitationLetterException("The sender's key does not prove its routing ID"))
                else -> Result.failure(IllegalStateException("presence directory unreachable"))
            }
    }

    private object FakeProcessor : IncomingEnvelopeProcessor {
        val senders = mutableListOf<String>()

        override suspend fun process(
            envelopeId: String,
            senderRoutingId: String,
            encodedTransportPayload: String
        ): Result<IncomingEnvelopeProcessingResult> =
            when (envelopeId.also { senders += senderRoutingId }) {
                FAILING -> Result.failure(IllegalStateException("database is busy"))
                REJECTED -> Result.success(IncomingEnvelopeProcessingResult.Rejected)
                else -> Result.success(IncomingEnvelopeProcessingResult.Processed)
            }
    }

    private class FakeMailboxRepository(
        private val pending: Map<String, List<FederatedEnvelope>?>,
        private var readyOnce: Set<String> = emptySet(),
        private val silentNodes: Set<String> = emptySet()
    ) : MailboxRepository {
        val acknowledged = mutableListOf<String>()
        val fetched = mutableListOf<String>()

        override suspend fun create(
            contactId: String,
            nodeId: String,
            routeEndpoint: String,
            accessEndpoint: String,
            sequence: Long,
            expiresAtEpochMilliseconds: Long
        ): Result<LocalMailboxCredential> = error("Not used")

        override suspend fun pending(credential: LocalMailboxCredential): Result<List<FederatedEnvelope>> =
            pending[credential.contactId]
                ?.let { Result.success(it).also { fetched += credential.contactId } }
                ?: Result.failure(IllegalStateException("node unreachable"))

        override suspend fun acknowledge(credential: LocalMailboxCredential, envelopeId: String): Result<Unit> {
            acknowledged += envelopeId
            return Result.success(Unit)
        }

        override suspend fun revoke(credential: LocalMailboxCredential): Result<Unit> = error("Not used")

        override suspend fun deliver(envelope: FederatedEnvelope): Result<Unit> = error("Not used")

        override suspend fun createInvitation(
            nodeId: String,
            routeEndpoint: String,
            accessEndpoint: String,
            expiresAtEpochMilliseconds: Long
        ): Result<LocalMailboxCredential> = error("Not used")

        override suspend fun depositInvitation(envelope: FederatedEnvelope): Result<Unit> = error("Not used")

        /** Like the node: answers at once when mailboxes hold envelopes, otherwise after its wait. */
        override suspend fun ready(
            accessEndpoint: String,
            credentials: List<LocalMailboxCredential>
        ): Result<Set<String>> {
            if (accessEndpoint in silentNodes) {
                delay(60_000.milliseconds)
                return Result.failure(IllegalStateException("The mailbox node did not answer"))
            }
            val ready = readyOnce.also { readyOnce = emptySet() }
            if (ready.isEmpty()) delay(8_000.milliseconds)
            return Result.success(ready)
        }
    }

    private class FakeMailboxRouteRepository(
        private val credentials: List<LocalMailboxCredential>,
        private val retiring: List<LocalMailboxCredential> = emptyList()
    ) : MailboxRouteRepository {
        override suspend fun localForContact(contactId: String) = error("Not used")

        override suspend fun remoteForRecipientRoutingId(routingId: String) = error("Not used")

        override suspend fun remoteForContact(contactId: String) = error("Not used")

        override suspend fun allLocal() = Result.success(credentials)

        override suspend fun saveLocal(credential: LocalMailboxCredential) = error("Not used")

        override suspend fun saveRemote(contactId: String, route: MailboxDeliveryRoute) = error("Not used")

        override suspend fun markLocalRevocationPending(contactId: String) = error("Not used")

        override suspend fun deleteLocal(contactId: String) = error("Not used")

        override suspend fun deleteRemote(contactId: String) = error("Not used")

        override suspend fun deleteAllRemote() = error("Not used")

        override suspend fun allRetiring() = Result.success(retiring)

        override suspend fun retireLocal(retiring: LocalMailboxCredential, replacement: LocalMailboxCredential) =
            error("Not used")

        override suspend fun saveRetiring(credential: LocalMailboxCredential) = error("Not used")

        override suspend fun markRetiringRevocationPending(contactId: String) = error("Not used")

        override suspend fun deleteRetiring(routeId: String) = error("Not used")

        override suspend fun revokeForContact(contactId: String) = error("Not used")

        override suspend fun revokeAll() = error("Not used")

        override suspend fun retryPendingRevocations() = error("Not used")
    }

    private companion object {
        const val UNREACHABLE = "contact-unreachable"
        const val REACHABLE = "contact-reachable"
        const val RETIRING = "contact-retiring"
        const val REVOKING = "contact-revoking"
        const val FAILING = "envelope-failing"
        const val PROCESSED = "envelope-processed"
        const val REJECTED = "envelope-rejected"
        const val LETTER = "letter"
        const val SPOOFED_LETTER = "letter-spoofed"
        const val UNCHECKED_LETTER = "letter-unchecked"

        fun envelope(id: String) =
            FederatedEnvelope(
                envelopeId = id,
                senderRoutingId = "sender",
                recipientDeviceRoutingId = "recipient",
                encryptedPayload = "payload",
                createdAtEpochMilliseconds = 0,
                expiresAtEpochMilliseconds = Long.MAX_VALUE
            )

        fun credential(contactId: String, accessEndpoint: String = "http://mailbox") =
            LocalMailboxCredential(
                contactId = contactId,
                deliveryRoute =
                    MailboxDeliveryRoute(
                        routeId = "route-$contactId",
                        nodeId = "node-a",
                        nodeEndpoint = "http://mailbox",
                        mailboxId = "mailbox-$contactId",
                        sendCapability = "send-capability",
                        sequence = 0,
                        expiresAtEpochMilliseconds = Long.MAX_VALUE,
                        identitySignature = byteArrayOf(1)
                    ),
                accessEndpoint = accessEndpoint,
                retrievalCapability = "retrieval-capability"
            )
    }
}
