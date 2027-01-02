package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.crypto.sealing.SealedMessageCipher
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.data.dto.ALIAS_CLAIM_CONTEXT
import com.cbgm.sparrow.feature.messaging.data.dto.AliasClaimDto
import com.cbgm.sparrow.feature.messaging.data.dto.AliasClaimRequestDto
import com.cbgm.sparrow.feature.messaging.data.dto.AliasClaimResultDto
import com.cbgm.sparrow.feature.messaging.data.dto.InvitationRouteDto
import com.cbgm.sparrow.feature.messaging.data.dto.SignedNodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.dto.UnsignedAliasClaimDto
import com.cbgm.sparrow.feature.messaging.data.dto.toMailboxDeliveryRouteDto
import com.cbgm.sparrow.feature.messaging.data.engine.ControlPlaneRelayPolicy
import com.cbgm.sparrow.feature.messaging.data.engine.NodeDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.domain.model.ControlPlaneEndpoint
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneNumberBindingStatus
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

/**
 * Claims the device's phone alias at every Control Plane the user has (from the directory or added by hand), through
 * the relays of the Control Plane HTTP client ([com.cbgm.sparrow.feature.messaging.data.engine.OnionRelayEngine]). For each
 * one it takes the presence directory's key from that Control Plane's own signed node directory, checked against its
 * pinned root, so neither a relay nor the gateway can swap in a key. A Control Plane whose root is not pinned yet is
 * skipped until the app has used it. Every claim names the device's invitation mailbox ([InvitationMailboxRepository])
 * with the identity's encryption key, so senders without a mailbox route of this device can still reach it. When the
 * Control Planes answer but none binds the number (another network, whose phone verifier never saw it), [binding] asks
 * for a verification on this network.
 */
internal class AliasClaimRemoteDataSource(
    private val controlPlaneHttpClient: HttpClient,
    private val controlPlaneConfiguration: ControlPlaneLocalDataSource,
    private val controlPlaneRelayPolicy: ControlPlaneRelayPolicy,
    private val nodeDirectoryVerifier: NodeDirectoryVerifier,
    private val transportConfigDto: TransportConfigDto,
    private val localIdentity: LocalTransportIdentityDataSource,
    private val signatureCrypto: DetachedSignatureCrypto,
    private val cipher: SealedMessageCipher,
    private val routingIdDataSource: RoutingIdLocalDataSource,
    private val phoneAttestationState: PhoneAttestationStateDataSource,
    private val phoneAttestationRemoteDataSource: PhoneAttestationRemoteDataSource,
    private val invitationMailbox: InvitationMailboxDataSource,
    private val json: Json,
    private val now: () -> Long = SystemClock::nowEpochMilliseconds
) : PhoneAliasBindingLocalDataSource {
    private val logger = SparrowLog.withTag("AliasClaimRemoteDataSource")

    /** The aliases at least one Control Plane bound to this device at the latest claim; kept in memory only. */
    private val boundAliases = MutableStateFlow<Set<String>>(emptySet())
    private val bindingState = MutableStateFlow(PhoneNumberBindingStatus.UNKNOWN)
    private val claimRequests = Channel<Unit>(Channel.CONFLATED)

    val binding: StateFlow<PhoneNumberBindingStatus> = bindingState.asStateFlow()

    /** Suspends until a claim is asked for before the next scheduled one ([requestClaim]); a request is never lost. */
    suspend fun awaitClaimRequest() {
        claimRequests.receive()
    }

    fun requestClaim() {
        claimRequests.trySend(Unit)
    }

    override suspend fun awaitBound(
        alias: String,
        timeoutMilliseconds: Long
    ) {
        withTimeout(timeoutMilliseconds.milliseconds) { boundAliases.first { aliases -> alias in aliases } }
    }

    /** Returns the aliases at least one Control Plane bound to [routingId]. */
    suspend fun claim(routingId: String): Set<String> {
        val alias = routingIdDataSource.getLocalBootstrapRoutingId().getOrNull() ?: return emptySet()
        val attestation = phoneAttestation(routingId)
        val signingKeyPair = localIdentity.require().signingKeyPair
        val invitationRoute = invitationRoute()
        val results =
            controlPlaneConfiguration.endpoints.value.distinctBy(ControlPlaneEndpoint::baseUrl).map { endpoint ->
                claimAt(endpoint.baseUrl, routingId, ClaimContent(listOf(alias), attestation, invitationRoute), signingKeyPair)
            }
        // The token proves the number once; it is not used again after a Control Plane answered its attestation.
        if (attestation != null && results.any { result -> result != ClaimOutcome.Unreachable }) {
            phoneAttestationState.clearToken()
        }
        val bound = results.filterIsInstance<ClaimOutcome.Bound>()
        bindingState.value =
            when {
                bound.any { result -> result.aliases.isNotEmpty() } -> PhoneNumberBindingStatus.BOUND
                // Answered, but nobody bound it (or refused its attestation): the number is not proven on this network.
                results.any { result -> result != ClaimOutcome.Unreachable } -> PhoneNumberBindingStatus.NEEDS_VERIFICATION
                else -> bindingState.value
            }
        logger.info {
            "Phone alias bound at ${bound.count { it.aliases.isNotEmpty() }} of ${results.size} Control Planes " +
                "(${results.count { it == ClaimOutcome.Unreachable }} unreachable or without pinned root)"
        }
        return bound.flatMap(ClaimOutcome.Bound::aliases).toSet().also { aliases -> boundAliases.value = aliases }
    }

    /**
     * The verifier's attestation while the sign-up token is still in memory, with its slot (a Firebase test number has
     * none); null without a token or when it failed.
     */
    private suspend fun phoneAttestation(routingId: String): String? {
        val token = phoneAttestationState.token() ?: return null
        val slot = phoneAttestationState.slot()
        return phoneAttestationRemoteDataSource
            .attest(token, slot, routingId)
            .onFailure { failure -> logger.warn { "Phone attestation failed: ${failure::class.simpleName}" } }
            .onFailure { failure -> failure.reportLimit() }
            .getOrNull()
    }

    /**
     * The invitation mailbox, renewed first when due. When it cannot be renewed now (offline), the newest one that
     * still lives: a claim without one would take it away from the presence directories.
     */
    private suspend fun invitationRoute(): InvitationRouteDto? {
        val mailbox =
            invitationMailbox
                .current()
                .onFailure { failure -> logger.warn { "Invitation mailbox not renewed: ${failure::class.simpleName}" } }
                .getOrNull()
                ?: invitationMailbox.receiving().getOrNull()?.firstOrNull()
                ?: return null
        return InvitationRouteDto(mailbox.deliveryRoute.toMailboxDeliveryRouteDto(), localIdentity.require().encryptionKeyPair.publicKey)
    }

    private suspend fun Throwable.reportLimit() {
        if (this is PhoneVerificationLimitReachedException) phoneAttestationState.reportLimitReached()
    }

    private suspend fun claimAt(
        baseUrl: String,
        routingId: String,
        content: ClaimContent,
        signingKeyPair: LocalSigningKeyPair
    ): ClaimOutcome =
        try {
            val key = aliasClaimKey(baseUrl)
            if (key == null) {
                ClaimOutcome.Unreachable
            } else {
                val sealed = sealedClaim(routingId, content, signingKeyPair, key)
                val result =
                    controlPlaneHttpClient
                        .post("${baseUrl.trimEnd('/')}/v1/alias-claims") {
                            contentType(ContentType.Application.Json)
                            setBody(json.encodeToString(AliasClaimRequestDto(sealed)))
                        }.body<AliasClaimResultDto>()
                ClaimOutcome.Bound(result.acceptedAliasIndexes.mapNotNull(content.aliases::getOrNull))
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (rejection: ClientRequestException) {
            logger.warn { "Alias claim refused with ${rejection.response.status.value}" }
            ClaimOutcome.Refused.takeIf { rejection.response.status == HttpStatusCode.Forbidden }
                ?: ClaimOutcome.Unreachable
        } catch (failure: Exception) {
            logger.warn { "Alias claim failed: ${failure::class.simpleName}" }
            ClaimOutcome.Unreachable
        }

    private suspend fun aliasClaimKey(baseUrl: String): ByteArray? {
        val root = controlPlaneRelayPolicy.trustedRoot(baseUrl) ?: return null
        val directory =
            json.decodeFromString<SignedNodeDirectoryDto>(
                controlPlaneHttpClient.get("${baseUrl.trimEnd('/')}/v1/nodes").bodyAsText()
            )
        nodeDirectoryVerifier
            .verify(
                signedDirectory = directory,
                trustedRootNodeId = root,
                supportedProtocolVersion = transportConfigDto.supportedProtocolVersion,
                nowEpochMilliseconds = now()
            ).getOrThrow()
        return directory.directory.aliasClaimKey
    }

    private suspend fun sealedClaim(
        routingId: String,
        content: ClaimContent,
        signingKeyPair: LocalSigningKeyPair,
        presenceKey: ByteArray
    ): ByteArray {
        val unsigned =
            UnsignedAliasClaimDto(
                routingId = routingId,
                clientSigningPublicKey = signingKeyPair.publicKey,
                aliases = content.aliases,
                phoneAttestation = content.attestation,
                invitationRoute = content.invitationRoute,
                issuedAtEpochMilliseconds = now()
            )
        val signature =
            signatureCrypto
                .sign(json.encodeToString(unsigned).encodeToByteArray(), signingKeyPair.privateKey)
                .getOrThrow()
        val claim =
            AliasClaimDto(
                routingId = unsigned.routingId,
                clientSigningPublicKey = unsigned.clientSigningPublicKey,
                aliases = unsigned.aliases,
                phoneAttestation = unsigned.phoneAttestation,
                invitationRoute = unsigned.invitationRoute,
                issuedAtEpochMilliseconds = unsigned.issuedAtEpochMilliseconds,
                signature = signature
            )
        return cipher.seal(json.encodeToString(claim).encodeToByteArray(), presenceKey, ALIAS_CLAIM_CONTEXT).getOrThrow()
    }

    private class ClaimContent(
        val aliases: List<String>,
        val attestation: String?,
        val invitationRoute: InvitationRouteDto?
    )

    private sealed interface ClaimOutcome {
        class Bound(
            val aliases: List<String>
        ) : ClaimOutcome

        data object Refused : ClaimOutcome

        data object Unreachable : ClaimOutcome
    }
}
