package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationTestWorld
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.PhoneAliasBindingLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.InvalidInvitationLetterException
import com.cbgm.sparrow.feature.messaging.domain.model.InvitationRouteMissingException
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class MailboxOutgoingWireSenderTest {
    private val world = InvitationTestWorld()
    private val bob = world.device("bob")
    private val mailboxes = RecordingMailboxRemoteDataSource()

    @Test
    fun aContactWithAMailboxGetsTheEnvelopePutIntoIt() =
        runTest {
            val acceptance = sender(FakeMailboxRouteLocalDataSource(ROUTE)).sendWithAcceptance("recipient-routing-id", "encoded-payload").getOrThrow()

            val delivered = mailboxes.delivered.single()
            assertEquals(ROUTE, delivered.mailboxRoute)
            assertEquals("encoded-payload", delivered.encryptedPayload)
            // The mailbox and the nodes on the way do not learn who writes to whom.
            assertEquals(FederatedEnvelope.HIDDEN_ROUTING_ID, delivered.senderRoutingId)
            assertEquals(FederatedEnvelope.HIDDEN_ROUTING_ID, delivered.recipientDeviceRoutingId)
            assertEquals(delivered.expiresAtEpochMilliseconds, acceptance.expiresAtEpochMilliseconds)
            assertTrue(world.mailboxes.deposited.isEmpty())
        }

    @Test
    fun theContactsRouteIsFoundByTheContactEvenWhenTheRoutingTableDoesNotKnowTheAddress() =
        runTest {
            sender(FakeMailboxRouteLocalDataSource(ROUTE, knowsAddress = false))
                .sendWithAcceptance("scrouting1_contact", "encoded-payload", recipientContactId = "contact")
                .getOrThrow()

            assertEquals(ROUTE, mailboxes.delivered.single().mailboxRoute)
        }

    @Test
    fun anUnreachableMailboxFailsTheSendSoTheOutboxRetriesIt() =
        runTest {
            mailboxes.fails = true

            assertTrue(sender(FakeMailboxRouteLocalDataSource(ROUTE)).send("recipient-routing-id", "encoded-payload").isFailure)
            assertTrue(world.mailboxes.deposited.isEmpty())
        }

    @Test
    fun aRouteOnANodeOutsideTheCurrentNetworkIsReplacedByTheRecipientsInvitationMailbox() =
        runTest {
            world.publish(bob)

            sender(FakeMailboxRouteLocalDataSource(ROUTE), nodes = listOf(NodeEndpoint("node-of-the-new-network", "wss://new.test/v1/gateway")))
                .sendWithAcceptance(bob.routingId, "encoded-payload")
                .getOrThrow()

            assertEquals(bob.route, world.mailboxes.deposited.single().mailboxRoute)
            assertTrue(mailboxes.delivered.isEmpty())
        }

    @Test
    fun withoutANodeDirectoryTheKnownRouteIsKept() =
        runTest {
            sender(FakeMailboxRouteLocalDataSource(ROUTE), nodes = null).send("recipient-routing-id", "encoded-payload").getOrThrow()

            assertEquals(ROUTE, mailboxes.delivered.single().mailboxRoute)
        }

    @Test
    fun withoutAMailboxRouteThePacketGoesIntoTheRecipientsInvitationMailbox() =
        runTest {
            world.publish(bob)

            val acceptance = sender().sendWithAcceptance(bob.routingId, "encoded-payload").getOrThrow()

            val envelope = world.mailboxes.deposited.single()
            assertEquals(bob.route, envelope.mailboxRoute)
            assertEquals(envelope.expiresAtEpochMilliseconds, acceptance.expiresAtEpochMilliseconds)
            assertTrue(mailboxes.delivered.isEmpty())
        }

    @Test
    fun aFirstInvitationIsSentAsTheOwnPhoneAliasOnceItIsBound() =
        runTest {
            world.publish(bob)
            val waitedFor = mutableListOf<String>()

            assertTrue(sender(binding = { alias, _ -> waitedFor += alias }).send(bob.alias, "encoded-payload").isSuccess)

            assertEquals(listOf("local-bootstrap-routing-id"), waitedFor)
            // The test sender's alias is not bound to its key in this world, so Bob refuses it: the alias was sent.
            assertIs<InvalidInvitationLetterException>(world.letters(bob).open(world.mailboxes.deposited.single()).exceptionOrNull())
        }

    @Test
    fun anInvitationToAKnownContactGoesToTheInvitationMailboxOfItsCurrentDeviceNotToTheContactsOldMailbox() =
        runTest {
            world.publish(bob)

            sender(FakeMailboxRouteLocalDataSource(ROUTE)).sendWithAcceptance(bob.alias, "encoded-payload", recipientContactId = "contact").getOrThrow()

            assertEquals(bob.route, world.mailboxes.deposited.single().mailboxRoute)
            assertTrue(mailboxes.delivered.isEmpty())
        }

    @Test
    fun aFirstInvitationWaitsInTheOutboxWhileTheOwnPhoneAliasIsNotBound() =
        runTest {
            world.publish(bob)
            val unbound = PhoneAliasBindingLocalDataSource { _, timeout -> withTimeout(timeout.milliseconds) { delay((timeout * 2).milliseconds) } }

            val failure = sender(binding = unbound).send(bob.alias, "encoded-payload").exceptionOrNull()

            assertIs<IllegalStateException>(failure)
            assertIs<TimeoutCancellationException>(failure.cause)
            assertTrue(world.mailboxes.deposited.isEmpty())
        }

    @Test
    fun aRecipientWithoutInvitationMailboxFailsTheSend() =
        runTest {
            assertIs<InvitationRouteMissingException>(sender().send("scrouting1_nobody", "encoded-payload").exceptionOrNull())
            assertTrue(world.mailboxes.deposited.isEmpty())
        }

    @Test
    fun localRoutingIdFailurePreventsTheSend() =
        runTest {
            world.publish(bob)
            val expectedError = IllegalStateException("local routing ID unavailable")

            val result = sender(localRoutingId = Result.failure(expectedError)).send(bob.routingId, "encoded-payload")

            assertSame(expectedError, result.exceptionOrNull())
            assertTrue(world.mailboxes.deposited.isEmpty())
        }

    private fun sender(
        routes: MailboxRouteLocalDataSource = FakeMailboxRouteLocalDataSource(route = null),
        binding: PhoneAliasBindingLocalDataSource = PhoneAliasBindingLocalDataSource { _, _ -> },
        localRoutingId: Result<String> = Result.success("local-routing-id"),
        nodes: List<NodeEndpoint>? = listOf(NodeEndpoint("node-b", "wss://b.test/v1/gateway"))
    ) = MailboxOutgoingWireSender(
        routingIdDataSource =
            object : RoutingIdLocalDataSource {
                override suspend fun getLocalRoutingId(): Result<String> = localRoutingId

                override suspend fun getLocalBootstrapRoutingId(): Result<String> = Result.success("local-bootstrap-routing-id")
            },
        transportConfigDto = TransportConfigDto(acknowledgementTimeoutMilliseconds = 2_500L),
        mailboxRoutes = routes,
        mailboxDataSource = mailboxes,
        invitationLetters = world.letters(world.device("alice")),
        binding = binding,
        nodeEndpoints =
            object : NodeEndpointRemoteDataSource {
                override suspend fun resolve(
                    localRoutingId: String,
                    forceRefresh: Boolean
                ): Result<List<NodeEndpoint>> = Result.success(nodes.orEmpty())

                override suspend fun resolveCached(localRoutingId: String): Result<List<NodeEndpoint>?> = Result.success(nodes)
            }
    )

    private class RecordingMailboxRemoteDataSource : MailboxRemoteDataSource {
        var fails = false
        val delivered = mutableListOf<FederatedEnvelope>()

        override suspend fun deliver(envelope: FederatedEnvelope): Result<Unit> =
            if (fails) {
                Result.failure(IllegalStateException("Mailbox delivery failed with 502"))
            } else {
                delivered += envelope
                Result.success(Unit)
            }

        override suspend fun create(
            contactId: String,
            nodeId: String,
            routeEndpoint: String,
            accessEndpoint: String,
            sequence: Long,
            expiresAtEpochMilliseconds: Long
        ): Result<LocalMailboxCredential> = error("Not used")

        override suspend fun createInvitation(
            nodeId: String,
            routeEndpoint: String,
            accessEndpoint: String,
            expiresAtEpochMilliseconds: Long
        ): Result<LocalMailboxCredential> = error("Not used")

        override suspend fun depositInvitation(envelope: FederatedEnvelope): Result<Unit> = error("Not used")

        override suspend fun pending(credential: LocalMailboxCredential): Result<List<FederatedEnvelope>> = error("Not used")

        override suspend fun acknowledge(
            credential: LocalMailboxCredential,
            envelopeId: String
        ): Result<Unit> = error("Not used")

        override suspend fun revoke(credential: LocalMailboxCredential): Result<Unit> = error("Not used")

        override suspend fun ready(
            accessEndpoint: String,
            credentials: List<LocalMailboxCredential>
        ): Result<Set<String>> = error("Not used")
    }

    /** Like the app's table: with [knowsAddress] false, only the lookup by contact finds the route. */
    private class FakeMailboxRouteLocalDataSource(
        private val route: MailboxDeliveryRoute?,
        private val knowsAddress: Boolean = true
    ) : MailboxRouteLocalDataSource {
        override suspend fun localForContact(contactId: String) = Result.success<LocalMailboxCredential?>(null)

        override suspend fun remoteForRecipientRoutingId(routingId: String) = Result.success(route.takeIf { knowsAddress })

        override suspend fun remoteForContact(contactId: String) = Result.success(route)

        override suspend fun allLocal() = Result.success(emptyList<LocalMailboxCredential>())

        override suspend fun saveLocal(credential: LocalMailboxCredential) = Result.success(Unit)

        override suspend fun saveRemote(
            contactId: String,
            route: MailboxDeliveryRoute
        ) = Result.success(Unit)

        override suspend fun markLocalRevocationPending(contactId: String) = Result.success(Unit)

        override suspend fun deleteLocal(contactId: String) = Result.success(Unit)

        override suspend fun deleteRemote(contactId: String) = Result.success(Unit)

        override suspend fun deleteAllRemote() = Result.success(Unit)

        override suspend fun allRetiring() = Result.success(emptyList<LocalMailboxCredential>())

        override suspend fun retireLocal(
            retiring: LocalMailboxCredential,
            replacement: LocalMailboxCredential
        ) = Result.success(Unit)

        override suspend fun saveRetiring(credential: LocalMailboxCredential) = Result.success(Unit)

        override suspend fun markRetiringRevocationPending(contactId: String) = Result.success(Unit)

        override suspend fun deleteRetiring(routeId: String) = Result.success(Unit)
    }

    private companion object {
        val ROUTE =
            MailboxDeliveryRoute(
                routeId = "route-1",
                nodeId = "node-b",
                nodeEndpoint = "https://node-b.example",
                mailboxId = "mailbox-1",
                sendCapability = "send-capability",
                sequence = 4L,
                expiresAtEpochMilliseconds = Long.MAX_VALUE,
                identitySignature = byteArrayOf(1, 2, 3)
            )
    }
}
