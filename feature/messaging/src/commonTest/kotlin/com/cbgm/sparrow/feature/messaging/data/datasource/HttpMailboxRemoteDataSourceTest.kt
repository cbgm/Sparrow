package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.crypto.hash.Sha256CryptoHash
import com.cbgm.sparrow.feature.messaging.data.engine.CircuitMailboxUnreachableException
import com.cbgm.sparrow.feature.messaging.data.engine.MailboxCreationWorkSolver
import com.cbgm.sparrow.feature.messaging.data.mapper.createGatewayJson
import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxGoneException
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxNodeUnavailableException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HttpMailboxRemoteDataSourceTest {
    @Test
    fun aDownNodeIsReportedAsUnavailable() =
        runTest {
            val result = gateway(HttpStatusCode.BadGateway).pending(credential)

            assertIs<MailboxNodeUnavailableException>(result.exceptionOrNull())
        }

    @Test
    fun aDownNodeAnsweredByItsProxyIsReportedAsUnavailable() =
        runTest {
            val result = remoteDataSource(HttpStatusCode.BadGateway).pending(credential)

            assertIs<MailboxNodeUnavailableException>(result.exceptionOrNull())
        }

    @Test
    fun deliveringToADownNodeIsReportedAsUnavailable() =
        runTest {
            val envelope =
                FederatedEnvelope(
                    envelopeId = "envelope",
                    senderRoutingId = FederatedEnvelope.HIDDEN_ROUTING_ID,
                    recipientDeviceRoutingId = FederatedEnvelope.HIDDEN_ROUTING_ID,
                    mailboxRoute = credential.deliveryRoute,
                    encryptedPayload = "x",
                    createdAtEpochMilliseconds = 1L,
                    expiresAtEpochMilliseconds = 2L
                )

            val result = remoteDataSource(HttpStatusCode.BadGateway).deliver(envelope)

            assertIs<MailboxNodeUnavailableException>(result.exceptionOrNull())
        }

    @Test
    fun aMailboxNodeTheSessionNodeCannotReachIsReportedAsUnavailable() =
        runTest {
            val gateway =
                HttpMailboxRemoteDataSource(
                    HttpClient(MockEngine { throw CircuitMailboxUnreachableException() }) {
                        install(ContentNegotiation) { json(createGatewayJson()) }
                    },
                    createGatewayJson(),
                    MailboxCreationWorkSolver(Sha256CryptoHash())
                )

            assertIs<MailboxNodeUnavailableException>(gateway.pending(credential).exceptionOrNull())
        }

    @Test
    fun aMailboxTheNodeNoLongerKnowsIsGone() =
        runTest {
            val result = remoteDataSource(HttpStatusCode.NotFound).pending(credential)

            assertIs<MailboxGoneException>(result.exceptionOrNull())
        }

    @Test
    fun aRefusedRequestIsNotTreatedAsADownNode() =
        runTest {
            val error = gateway(HttpStatusCode.Unauthorized).pending(credential).exceptionOrNull()

            assertFalse(error is MailboxNodeUnavailableException)
        }

    @Test
    fun anUnreadableEnvelopeIsAcknowledgedAndTheRestArrive() =
        runTest {
            val deleted = mutableListOf<String>()
            val engine =
                MockEngine { request ->
                    if (request.method == HttpMethod.Delete) {
                        deleted += request.url.encodedPath.substringAfterLast('/')
                        respond(content = "", status = HttpStatusCode.NoContent)
                    } else {
                        respond(
                            content =
                                """{"envelopes":[{"envelopeId":"broken"},""" +
                                    """{"envelopeId":"fine","senderRoutingId":"a","recipientDeviceRoutingId":"b",""" +
                                    """"encryptedPayload":"x","createdAtEpochMilliseconds":1,"expiresAtEpochMilliseconds":2}]}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json")
                        )
                    }
                }
            val gateway =
                HttpMailboxRemoteDataSource(
                    HttpClient(engine) {
                        expectSuccess = true
                        install(ContentNegotiation) { json(createGatewayJson()) }
                    },
                    createGatewayJson(),
                    MailboxCreationWorkSolver(Sha256CryptoHash())
                )

            val envelopes = gateway.pending(credential).getOrThrow()

            assertEquals(listOf("fine"), envelopes.map { it.envelopeId })
            assertEquals(listOf("broken"), deleted)
        }

    @Test
    fun eachCircuitWaitsOnlyForItsOwnMailboxes() =
        runTest {
            val bodies = mutableListOf<String>()
            val bodiesLock = Mutex()
            val bothWaitsSent = CompletableDeferred<Unit>()
            val engine =
                MockEngine { request ->
                    val body = (request.body as io.ktor.http.content.TextContent).text
                    // The first answer ends the other wait, so both are held until both have arrived.
                    bodiesLock.withLock {
                        bodies += body
                        if (bodies.size == 2) bothWaitsSent.complete(Unit)
                    }
                    bothWaitsSent.await()
                    respond(
                        content = """{"ready":["${if ("box-a" in body) "box-a" else "box-b"}"]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                }
            val gateway =
                HttpMailboxRemoteDataSource(
                    HttpClient(engine) { install(ContentNegotiation) { json(createGatewayJson()) } },
                    createGatewayJson(),
                    MailboxCreationWorkSolver(Sha256CryptoHash()),
                    circuitSlot = { contactId -> if (contactId == "contact-box-a") 0 else 1 }
                )

            val ready = gateway.ready("https://node.test", listOf(credentialFor("box-a"), credentialFor("box-b"))).getOrThrow()

            assertTrue(ready.isNotEmpty() && ready.all { it == "box-a" || it == "box-b" })
            assertEquals(2, bodies.size)
            assertEquals(1, bodies.count { "box-a" in it && "box-b" !in it })
        }

    @Test
    fun aCircuitWhoseWaitDoesNotAnswerNeverHoldsBackAnother() =
        runTest {
            val engine =
                MockEngine { request ->
                    val body = (request.body as io.ktor.http.content.TextContent).text
                    if ("box-a" in body) awaitCancellation()
                    respond(
                        content = """{"ready":["box-b"]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                }
            val gateway =
                HttpMailboxRemoteDataSource(
                    HttpClient(engine) { install(ContentNegotiation) { json(createGatewayJson()) } },
                    createGatewayJson(),
                    MailboxCreationWorkSolver(Sha256CryptoHash()),
                    circuitSlot = { contactId -> if (contactId == "contact-box-a") 0 else 1 }
                )

            val ready = gateway.ready("https://node.test", listOf(credentialFor("box-a"), credentialFor("box-b"))).getOrThrow()

            assertEquals(setOf("box-b"), ready)
        }

    private fun credentialFor(mailboxId: String) =
        credential.copy(contactId = "contact-$mailboxId", deliveryRoute = credential.deliveryRoute.copy(mailboxId = mailboxId))

    /** Like the app's mailbox client: status codes are checked by the gateway, not thrown by the client. */
    private fun remoteDataSource(status: HttpStatusCode) =
        HttpMailboxRemoteDataSource(
            HttpClient(MockEngine { respond(content = "", status = status) }) {
                install(ContentNegotiation) { json(createGatewayJson()) }
            },
            createGatewayJson(),
            MailboxCreationWorkSolver(Sha256CryptoHash())
        )

    private fun gateway(status: HttpStatusCode) =
        HttpMailboxRemoteDataSource(
            HttpClient(MockEngine { respond(content = "", status = status) }) { expectSuccess = true },
            createGatewayJson(),
            MailboxCreationWorkSolver(Sha256CryptoHash())
        )

    private val credential =
        LocalMailboxCredential(
            contactId = "contact",
            deliveryRoute =
                MailboxDeliveryRoute(
                    routeId = "route",
                    nodeId = "node",
                    nodeEndpoint = "https://node.example.org",
                    mailboxId = "mailbox",
                    sendCapability = "send",
                    sequence = 0L,
                    expiresAtEpochMilliseconds = Long.MAX_VALUE,
                    identitySignature = byteArrayOf()
                ),
            accessEndpoint = "https://node.example.org",
            retrievalCapability = "retrieve"
        )
}
