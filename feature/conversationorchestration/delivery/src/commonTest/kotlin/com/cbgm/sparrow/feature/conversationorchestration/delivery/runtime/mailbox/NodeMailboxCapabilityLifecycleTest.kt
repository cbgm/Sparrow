package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox

import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeMailboxUseCase
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute
import com.cbgm.sparrow.protocol.mailbox.MailboxRouteRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NodeMailboxCapabilityLifecycleTest {
    @Test
    fun failedRevocationIsPersistedAndRetriedWithoutFailingTheCaller() =
        runTest {
            val repository = FakeMailboxRouteRepository(credential())
            val mailboxRepository = FakeMailboxRepository(failRevocation = true)
            val lifecycle = NodeMailboxCapabilityLifecycle(repository, RevokeMailboxUseCase(mailboxRepository))

            assertTrue(lifecycle.revokeForContact(CONTACT_ID).isSuccess)
            assertTrue(repository.remoteDeleted)
            assertTrue(repository.credential?.revocationPending == true)

            assertEquals(0, lifecycle.retryPendingRevocations().getOrThrow())
            assertTrue(repository.credential?.revocationPending == true)

            mailboxRepository.failRevocation = false
            assertEquals(1, lifecycle.retryPendingRevocations().getOrThrow())
            assertNull(repository.credential)
            assertEquals(3, mailboxRepository.revocationAttempts)
        }

    @Test
    fun unreachableNodeDefersRevocation() =
        runTest {
            val repository = FakeMailboxRouteRepository(credential())
            val mailboxRepository = FakeMailboxRepository(failRevocation = true, failure = ConnectTimeoutException())
            val lifecycle = NodeMailboxCapabilityLifecycle(repository, RevokeMailboxUseCase(mailboxRepository))

            assertTrue(lifecycle.revokeForContact(CONTACT_ID).isSuccess)
            assertTrue(repository.credential?.revocationPending == true)
        }

    @Test
    fun successfulRevocationRemovesLocalAndRemoteRoutes() =
        runTest {
            val repository = FakeMailboxRouteRepository(credential())
            val mailboxRepository = FakeMailboxRepository(failRevocation = false)
            val lifecycle = NodeMailboxCapabilityLifecycle(repository, RevokeMailboxUseCase(mailboxRepository))

            lifecycle.revokeForContact(CONTACT_ID).getOrThrow()

            assertTrue(repository.remoteDeleted)
            assertNull(repository.credential)
            assertEquals(1, mailboxRepository.revocationAttempts)
            assertFalse(lifecycle.retryPendingRevocations().isFailure)
        }

    @Test
    fun revokingAContactAlsoRevokesItsRetiringMailbox() =
        runTest {
            val old = credential().let { it.copy(deliveryRoute = it.deliveryRoute.copy(routeId = "old-route")) }
            val repository = FakeMailboxRouteRepository(credential(), mutableListOf(old))
            val mailboxRepository = FakeMailboxRepository(failRevocation = true)
            val lifecycle = NodeMailboxCapabilityLifecycle(repository, RevokeMailboxUseCase(mailboxRepository))

            assertTrue(lifecycle.revokeForContact(CONTACT_ID).isSuccess)
            // A failed revocation stays pending, so the retiring mailbox is no longer read.
            assertTrue(repository.retiring.single().revocationPending)

            mailboxRepository.failRevocation = false
            assertEquals(2, lifecycle.retryPendingRevocations().getOrThrow())
            assertTrue(repository.retiring.isEmpty())
            assertNull(repository.credential)
        }

    private class FakeMailboxRouteRepository(
        var credential: LocalMailboxCredential?,
        val retiring: MutableList<LocalMailboxCredential> = mutableListOf()
    ) : MailboxRouteRepository {
        var remoteDeleted = false

        override suspend fun allRetiring() = Result.success(retiring.toList())

        override suspend fun retireLocal(retiring: LocalMailboxCredential, replacement: LocalMailboxCredential) =
            error("Not used")

        override suspend fun saveRetiring(credential: LocalMailboxCredential) = error("Not used")

        override suspend fun markRetiringRevocationPending(contactId: String): Result<Unit> {
            retiring.replaceAll { stored ->
                if (stored.contactId == contactId) stored.copy(revocationPending = true) else stored
            }
            return Result.success(Unit)
        }

        override suspend fun deleteRetiring(routeId: String): Result<Unit> {
            retiring.removeAll { stored -> stored.deliveryRoute.routeId == routeId }
            return Result.success(Unit)
        }

        override suspend fun localForContact(contactId: String) = Result.success(credential)

        override suspend fun remoteForRecipientRoutingId(routingId: String) =
            Result.success<MailboxDeliveryRoute?>(null)

        override suspend fun remoteForContact(contactId: String) = Result.success<MailboxDeliveryRoute?>(null)

        override suspend fun allLocal() = Result.success(listOfNotNull(credential))

        override suspend fun saveLocal(credential: LocalMailboxCredential): Result<Unit> {
            this.credential = credential
            return Result.success(Unit)
        }

        override suspend fun saveRemote(
            contactId: String,
            route: MailboxDeliveryRoute
        ) = Result.success(Unit)

        override suspend fun markLocalRevocationPending(contactId: String): Result<Unit> {
            credential = credential?.copy(revocationPending = true)
            return Result.success(Unit)
        }

        override suspend fun deleteLocal(contactId: String): Result<Unit> {
            credential = null
            return Result.success(Unit)
        }

        override suspend fun deleteRemote(contactId: String): Result<Unit> {
            remoteDeleted = true
            return Result.success(Unit)
        }

        override suspend fun deleteAllRemote(): Result<Unit> {
            remoteDeleted = true
            return Result.success(Unit)
        }
    }

    // Named like the platform exception that a connect timeout raises.
    private class ConnectTimeoutException : Exception("connect timeout")

    private class FakeMailboxRepository(
        var failRevocation: Boolean,
        private val failure: Exception = IllegalStateException("offline")
    ) : MailboxRepository {
        var revocationAttempts = 0

        override suspend fun create(
            contactId: String,
            nodeId: String,
            routeEndpoint: String,
            accessEndpoint: String,
            sequence: Long,
            expiresAtEpochMilliseconds: Long
        ): Result<LocalMailboxCredential> = error("Not used")

        override suspend fun pending(credential: LocalMailboxCredential) =
            Result.success(emptyList<FederatedEnvelope>())

        override suspend fun acknowledge(
            credential: LocalMailboxCredential,
            envelopeId: String
        ) = Result.success(Unit)

        override suspend fun revoke(credential: LocalMailboxCredential): Result<Unit> {
            revocationAttempts += 1
            return if (failRevocation) {
                Result.failure(failure)
            } else {
                Result.success(Unit)
            }
        }

        override suspend fun deliver(envelope: FederatedEnvelope): Result<Unit> = error("Not used")

        override suspend fun createInvitation(
            nodeId: String,
            routeEndpoint: String,
            accessEndpoint: String,
            expiresAtEpochMilliseconds: Long
        ): Result<LocalMailboxCredential> = error("Not used")

        override suspend fun depositInvitation(envelope: FederatedEnvelope): Result<Unit> = error("Not used")

        override suspend fun ready(
            accessEndpoint: String,
            credentials: List<LocalMailboxCredential>
        ): Result<Set<String>> = error("Not used")
    }

    private companion object {
        const val CONTACT_ID = "contact-1"

        fun credential() =
            LocalMailboxCredential(
                contactId = CONTACT_ID,
                deliveryRoute =
                    MailboxDeliveryRoute(
                        routeId = "route-1",
                        nodeId = "node-a",
                        nodeEndpoint = "http://mailbox",
                        mailboxId = "mailbox-1",
                        sendCapability = "send-capability",
                        sequence = 0,
                        expiresAtEpochMilliseconds = Long.MAX_VALUE,
                        identitySignature = byteArrayOf(1)
                    ),
                accessEndpoint = "http://mailbox",
                retrievalCapability = "retrieval-capability"
            )
    }
}
