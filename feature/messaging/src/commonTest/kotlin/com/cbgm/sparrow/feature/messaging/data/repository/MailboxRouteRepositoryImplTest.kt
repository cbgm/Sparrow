package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MailboxRouteRepositoryImplTest {
    @Test
    fun failedRevocationIsPersistedAndRetriedWithoutFailingTheCaller() =
        runTest {
            val routes = FakeMailboxRouteLocalDataSource(credential())
            val mailboxes = FakeMailboxRemoteDataSource(failRevocation = true)
            val repository = MailboxRouteRepositoryImpl(routes, mailboxes)

            assertTrue(repository.revokeForContact(CONTACT_ID).isSuccess)
            assertTrue(routes.remoteDeleted)
            assertTrue(routes.credential?.revocationPending == true)

            assertEquals(0, repository.retryPendingRevocations().getOrThrow())
            assertTrue(routes.credential?.revocationPending == true)

            mailboxes.failRevocation = false
            assertEquals(1, repository.retryPendingRevocations().getOrThrow())
            assertNull(routes.credential)
            assertEquals(3, mailboxes.revocationAttempts)
        }

    @Test
    fun unreachableNodeDefersRevocation() =
        runTest {
            val routes = FakeMailboxRouteLocalDataSource(credential())
            val mailboxes = FakeMailboxRemoteDataSource(failRevocation = true, failure = ConnectTimeoutException())
            val repository = MailboxRouteRepositoryImpl(routes, mailboxes)

            assertTrue(repository.revokeForContact(CONTACT_ID).isSuccess)
            assertTrue(routes.credential?.revocationPending == true)
        }

    @Test
    fun successfulRevocationRemovesLocalAndRemoteRoutes() =
        runTest {
            val routes = FakeMailboxRouteLocalDataSource(credential())
            val mailboxes = FakeMailboxRemoteDataSource(failRevocation = false)
            val repository = MailboxRouteRepositoryImpl(routes, mailboxes)

            repository.revokeForContact(CONTACT_ID).getOrThrow()

            assertTrue(routes.remoteDeleted)
            assertNull(routes.credential)
            assertEquals(1, mailboxes.revocationAttempts)
            assertFalse(repository.retryPendingRevocations().isFailure)
        }

    @Test
    fun revokingAContactAlsoRevokesItsRetiringMailbox() =
        runTest {
            val old = credential().let { it.copy(deliveryRoute = it.deliveryRoute.copy(routeId = "old-route")) }
            val routes = FakeMailboxRouteLocalDataSource(credential(), mutableListOf(old))
            val mailboxes = FakeMailboxRemoteDataSource(failRevocation = true)
            val repository = MailboxRouteRepositoryImpl(routes, mailboxes)

            assertTrue(repository.revokeForContact(CONTACT_ID).isSuccess)
            // A failed revocation stays pending, so the retiring mailbox is no longer read.
            assertTrue(routes.retiring.single().revocationPending)

            mailboxes.failRevocation = false
            assertEquals(2, repository.retryPendingRevocations().getOrThrow())
            assertTrue(routes.retiring.isEmpty())
            assertNull(routes.credential)
        }

    private class FakeMailboxRouteLocalDataSource(
        var credential: LocalMailboxCredential?,
        val retiring: MutableList<LocalMailboxCredential> = mutableListOf()
    ) : MailboxRouteLocalDataSource {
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

    private class FakeMailboxRemoteDataSource(
        var failRevocation: Boolean,
        private val failure: Exception = IllegalStateException("offline")
    ) : MailboxRemoteDataSource {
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
