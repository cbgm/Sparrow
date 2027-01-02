package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.dto.CreateMailboxRequestDto
import com.cbgm.sparrow.feature.messaging.data.dto.CreateMailboxResponseDto
import com.cbgm.sparrow.feature.messaging.data.dto.FederatedEnvelopeDto
import com.cbgm.sparrow.feature.messaging.data.dto.MailboxCreationWorkDto
import com.cbgm.sparrow.feature.messaging.data.dto.MailboxEnvelopeRequestDto
import com.cbgm.sparrow.feature.messaging.data.dto.MailboxWaitEntryDto
import com.cbgm.sparrow.feature.messaging.data.dto.MailboxWaitRequestDto
import com.cbgm.sparrow.feature.messaging.data.dto.MailboxWaitResponseDto
import com.cbgm.sparrow.feature.messaging.data.dto.toDomain
import com.cbgm.sparrow.feature.messaging.data.dto.toDto
import com.cbgm.sparrow.feature.messaging.data.dto.toMailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.data.engine.MailboxCreationWorkSolver
import com.cbgm.sparrow.feature.messaging.data.mapper.MAILBOX_GONE
import com.cbgm.sparrow.feature.messaging.data.mapper.checkMailboxStatus
import com.cbgm.sparrow.feature.messaging.data.mapper.decodeEnvelopes
import com.cbgm.sparrow.feature.messaging.data.mapper.markingNodeUnavailable
import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.InvitationMailbox
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal class HttpMailboxRemoteDataSource internal constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val mailboxCreationWorkSolver: MailboxCreationWorkSolver,
    private val circuitSlot: (String) -> Int = { 0 }
) : MailboxRemoteDataSource {
    private val logger = SparrowLog.withTag("HttpMailboxRemoteDataSource")

    override suspend fun create(
        contactId: String,
        nodeId: String,
        routeEndpoint: String,
        accessEndpoint: String,
        sequence: Long,
        expiresAtEpochMilliseconds: Long
    ): Result<LocalMailboxCredential> =
        safeSuspendCall(logFailure = false) {
            open(contactId, accessEndpoint) { work -> CreateMailboxRequestDto(nodeId, routeEndpoint, sequence, expiresAtEpochMilliseconds, work) }
        }

    override suspend fun createInvitation(
        nodeId: String,
        routeEndpoint: String,
        accessEndpoint: String,
        expiresAtEpochMilliseconds: Long
    ): Result<LocalMailboxCredential> =
        safeSuspendCall(logFailure = false) {
            open(InvitationMailbox.CONTACT_ID, accessEndpoint) { work ->
                CreateMailboxRequestDto(nodeId, routeEndpoint, routeSequence = 0L, expiresAtEpochMilliseconds, work, invitation = true)
            }
        }

    private suspend fun open(
        contactId: String,
        accessEndpoint: String,
        request: (MailboxCreationWorkDto) -> CreateMailboxRequestDto
    ): LocalMailboxCredential {
        val work = mailboxCreationWorkSolver.solve()
        val response =
            httpClient.post("${accessEndpoint.trimEnd('/')}/v1/mailboxes") {
                attributes.put(CircuitKey, contactId)
                contentType(ContentType.Application.Json)
                setBody(request(work))
            }
        response.checkMailboxStatus("Mailbox creation", accepted = response.status == HttpStatusCode.Created)
        val created = response.body<CreateMailboxResponseDto>()
        return LocalMailboxCredential(
            contactId = contactId,
            deliveryRoute = created.deliveryRoute.toMailboxDeliveryRoute(),
            accessEndpoint = accessEndpoint,
            retrievalCapability = created.retrievalCapability
        )
    }

    override suspend fun pending(credential: LocalMailboxCredential) =
        safeSuspendCall(logFailure = false) {
            val route = credential.deliveryRoute
            val response =
                httpClient.get(
                    "${credential.accessEndpoint.trimEnd('/')}/v1/mailboxes/${route.mailboxId}/envelopes"
                ) {
                    attributes.put(CircuitKey, credential.contactId)
                    bearerAuth(credential.retrievalCapability)
                }
            response.checkMailboxStatus("Mailbox retrieval", accepted = response.status.isSuccess())
            val envelopes = response.body<JsonObject>()["envelopes"] as? JsonArray ?: JsonArray(emptyList())
            val decoded = json.decodeEnvelopes<FederatedEnvelopeDto>(envelopes)
            decoded.unreadableEnvelopeIds.forEach { envelopeId ->
                acknowledge(credential, envelopeId)
                    .onSuccess { logger.warn { "Unreadable mailbox envelope dropped: envelopeId=$envelopeId" } }
            }
            decoded.envelopes.map(FederatedEnvelopeDto::toDomain)
        }.markingNodeUnavailable()

    override suspend fun acknowledge(
        credential: LocalMailboxCredential,
        envelopeId: String
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val route = credential.deliveryRoute
            val response =
                httpClient.delete(
                    "${credential.accessEndpoint.trimEnd('/')}/v1/mailboxes/${route.mailboxId}/envelopes/$envelopeId"
                ) {
                    attributes.put(CircuitKey, credential.contactId)
                    bearerAuth(credential.retrievalCapability)
                }
            response.checkMailboxStatus("Mailbox acknowledgement", accepted = response.status == HttpStatusCode.NoContent)
        }.markingNodeUnavailable()

    override suspend fun revoke(credential: LocalMailboxCredential): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val route = credential.deliveryRoute
            val response =
                httpClient.delete(
                    "${credential.accessEndpoint.trimEnd('/')}/v1/mailboxes/${route.mailboxId}"
                ) {
                    attributes.put(CircuitKey, credential.contactId)
                    bearerAuth(credential.retrievalCapability)
                }
            check(response.status == HttpStatusCode.NoContent || response.status in MAILBOX_GONE) {
                "Mailbox revocation failed with ${response.status}"
            }
        }

    override suspend fun deliver(envelope: FederatedEnvelope): Result<Unit> =
        safeSuspendCall(logFailure = false) { put(MailboxEnvelopeRequestDto(envelope.toDto())) }.markingNodeUnavailable()

    override suspend fun depositInvitation(envelope: FederatedEnvelope): Result<Unit> =
        safeSuspendCall(logFailure = false) { put(MailboxEnvelopeRequestDto(envelope.toDto(), depositWork = mailboxCreationWorkSolver.solve())) }.markingNodeUnavailable()

    private suspend fun put(request: MailboxEnvelopeRequestDto) {
        val route = requireNotNull(request.envelope.mailboxRoute) { "The envelope names no mailbox" }
        val response =
            httpClient.post("${route.nodeEndpoint.trimEnd('/')}/v1/mailboxes/${route.mailboxId}/envelopes") {
                attributes.put(CircuitKey, route.mailboxId)
                bearerAuth(route.sendCapability)
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        response.checkMailboxStatus("Mailbox delivery", accepted = response.status == HttpStatusCode.Accepted)
    }

    /**
     * One wait per circuit, each naming only that circuit's mailboxes, so no session node sees them all. The first wait
     * that reports envelopes answers at once and ends the others: a circuit whose session node does not reach the
     * mailbox node (its wait runs into a timeout) never holds back what another reports. Fails only when every wait failed.
     */
    override suspend fun ready(
        accessEndpoint: String,
        credentials: List<LocalMailboxCredential>
    ): Result<Set<String>> =
        safeSuspendCall(logFailure = false) {
            val onCircuits = credentials.groupBy { credential -> circuitSlot(credential.contactId) }.values
            val outcomes = Channel<Result<List<String>>>(onCircuits.size)
            coroutineScope {
                val waits = onCircuits.map { onCircuit -> launch { outcomes.send(waitOutcome(accessEndpoint, onCircuit)) } }
                firstReady(outcomes, onCircuits.size).also { waits.forEach(Job::cancel) }
            }
        }.markingNodeUnavailable()

    private suspend fun waitOutcome(
        accessEndpoint: String,
        credentials: List<LocalMailboxCredential>
    ): Result<List<String>> =
        try {
            Result.success(wait(accessEndpoint, credentials))
        } catch (failure: Exception) {
            // Only this wait's own cancellation ends it; one from a closed circuit is a failed wait.
            if (failure is CancellationException) currentCoroutineContext().ensureActive()
            Result.failure(failure)
        }

    private suspend fun firstReady(
        outcomes: Channel<Result<List<String>>>,
        count: Int
    ): Set<String> {
        var failure: Throwable? = null
        var answered = 0
        repeat(count) {
            outcomes.receive()
                .onSuccess { ready ->
                    answered++
                    if (ready.isNotEmpty()) return ready.toSet()
                }.onFailure { error -> failure = error }
        }
        failure?.takeIf { answered == 0 }?.let { throw it }
        return emptySet()
    }

    private suspend fun wait(
        accessEndpoint: String,
        credentials: List<LocalMailboxCredential>
    ): List<String> {
        val response =
            httpClient.post("${accessEndpoint.trimEnd('/')}/v1/mailboxes/wait") {
                attributes.put(CircuitKey, credentials.first().contactId)
                contentType(ContentType.Application.Json)
                setBody(
                    MailboxWaitRequestDto(
                        credentials.map { credential -> MailboxWaitEntryDto(credential.deliveryRoute.mailboxId, credential.retrievalCapability) }
                    )
                )
            }
        response.checkMailboxStatus("Waiting for mailbox envelopes", accepted = response.status.isSuccess())
        return response.body<MailboxWaitResponseDto>().ready
    }
}
