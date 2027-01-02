package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchDto
import com.cbgm.sparrow.feature.messaging.data.dto.DirectoryPayloadDto
import com.cbgm.sparrow.feature.messaging.data.dto.DirectoryPlaneDto
import com.cbgm.sparrow.feature.messaging.data.dto.SignedDirectoryDownloadDto
import com.cbgm.sparrow.feature.messaging.data.dto.TrustedControlPlaneDto
import com.cbgm.sparrow.feature.messaging.data.dto.VouchedControlPlaneDto
import com.cbgm.sparrow.feature.messaging.data.engine.ControlPlaneDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.data.engine.ControlPlaneVouchVerifier
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Owns the pinned directory identity, anti-rollback state and authenticated offline snapshot, and the Control Planes
 * added by vouches of trusted Control Planes ([ControlPlaneVouchVerifier]).
 */
internal class VerifiedControlPlaneDirectoryLocalDataSource(
    private val configuration: ControlPlaneLocalDataSource,
    private val controlPlaneDirectoryVerifier: ControlPlaneDirectoryVerifier,
    private val controlPlaneVouchVerifier: ControlPlaneVouchVerifier,
    private val dataStore: SparrowDataStore,
    private val json: Json,
    private val now: () -> Long = SystemClock::nowEpochMilliseconds
) {
    private val logger = SparrowLog.withTag("ControlPlaneDirectory")
    private var loaded = false
    private var lastVerified: DirectoryPayloadDto? = null
    private var trustedPublicKey: String? = null
    private var stalePlanesByBaseUrl: Map<String, StaleDirectoryPlaneDto> = emptyMap()

    // The vouches last published by each trusted Control Plane, by its identity; kept for the offline snapshot.
    private var vouchesByVoucher: Map<String, List<ControlPlaneVouchDto>> = emptyMap()
    private var vouchedPlanes: List<VouchedControlPlaneDto> = emptyList()

    val hasCachedSnapshot: Boolean get() = lastVerified != null

    /** The Control Planes whose vouches count: the Directory's and the vouched ones. */
    fun trustedPlanes(): List<TrustedControlPlaneDto> =
        lastVerified?.controlPlanes.orEmpty().map { plane ->
            TrustedControlPlaneDto(plane.controlPlaneId, plane.baseUrl, plane.publicKey)
        } + vouchedPlanes.map(VouchedControlPlaneDto::plane)

    /**
     * Applies what the trusted Control Planes publish now ([published], by identity); a plane that could not be asked
     * keeps its earlier vouches. Returns how many Control Planes the vouches add.
     */
    suspend fun acceptVouches(published: Map<String, List<ControlPlaneVouchDto>>): Int {
        val payload = lastVerified ?: return 0
        val trustedIds = trustedPlanes().mapTo(mutableSetOf(), TrustedControlPlaneDto::controlPlaneId)
        val next = (vouchesByVoucher + published).filterKeys(trustedIds::contains)
        if (next == vouchesByVoucher) return vouchedPlanes.size
        vouchesByVoucher = next
        dataStore.edit { putString(KEY_VOUCHES, json.encodeToString(next)) }
        applyVouches(payload)
        return vouchedPlanes.size
    }

    suspend fun restore() {
        if (loaded) return
        val storedKey = dataStore.getString(KEY_TRUSTED_DIRECTORY_PUBLIC_KEY)
        val storedEnvelope = dataStore.getString(KEY_SIGNED_ENVELOPE)
        val storedStalePlanes = dataStore.getString(KEY_STALE_DISCOVERED_PLANES)
        val storedVouches = dataStore.getString(KEY_VOUCHES)
        loaded = true
        vouchesByVoucher = decodeVouches(storedVouches)
        // Never replace an existing pin merely because its cached envelope is corrupt.
        trustedPublicKey = storedKey?.takeIf(String::isNotBlank)
        stalePlanesByBaseUrl = decodeStalePlanes(storedStalePlanes)
        val restoredKey = trustedPublicKey
        if (restoredKey == null || storedEnvelope == null) return
        try {
            val payload = controlPlaneDirectoryVerifier.verify(storedEnvelope, restoredKey, allowExpired = true)
            applyRestored(payload)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            logger.warn { "Ignoring invalid cached Control Plane directory: ${error.message}" }
        }
    }

    suspend fun accept(download: SignedDirectoryDownloadDto, saveUrl: Boolean): Int {
        require(trustedPublicKey == null || trustedPublicKey == download.publicKey) {
            "Directory signing identity changed; refusing silent replacement"
        }
        val payload = controlPlaneDirectoryVerifier.verify(download.envelope, download.publicKey)
        val signedKeyId = json.parseToJsonElement(download.envelope).jsonObject
            .getValue("keyId").jsonPrimitive.content
        require(signedKeyId == download.keyId) {
            "Directory bootstrap key ID differs from signed snapshot"
        }
        checkNoRollback(payload)
        require(saveUrl || configuration.directoryUrl.value == download.baseUrl) {
            "Configured signed directory changed during refresh"
        }

        val nextStalePlanes = nextStalePlanes(payload)
        val nextVouchedPlanes = vouchedPlanes(payload)
        configuration.replaceVerifiedDirectory(
            rootsByBaseUrl = mergedRoots(payload, nextVouchedPlanes, nextStalePlanes),
            staleBaseUrls = nextStalePlanes.keys,
            vouchedBaseUrls = nextVouchedPlanes.mapTo(mutableSetOf()) { it.plane.baseUrl }
        ).getOrThrow()

        // Save the trusted key only after validating the complete signed snapshot.
        dataStore.edit {
            putString(KEY_TRUSTED_DIRECTORY_PUBLIC_KEY, download.publicKey)
            putString(KEY_SIGNED_ENVELOPE, download.envelope)
            if (nextStalePlanes.isEmpty()) {
                removeString(KEY_STALE_DISCOVERED_PLANES)
            } else {
                putString(
                    KEY_STALE_DISCOVERED_PLANES,
                    json.encodeToString(nextStalePlanes.values.toList())
                )
            }
        }
        trustedPublicKey = download.publicKey
        stalePlanesByBaseUrl = nextStalePlanes
        vouchedPlanes = nextVouchedPlanes
        lastVerified = payload
        if (saveUrl) configuration.setDirectoryUrl(download.baseUrl).getOrThrow()
        return configuration.directoryBaseUrls.value.size
    }

    suspend fun forgetAfterRemoval() {
        require(configuration.directoryUrl.value == null) {
            "Remove the configured directory before resetting its signing key"
        }
        dataStore.edit {
            removeString(KEY_TRUSTED_DIRECTORY_PUBLIC_KEY)
            removeString(KEY_SIGNED_ENVELOPE)
            removeString(KEY_STALE_DISCOVERED_PLANES)
            removeString(KEY_VOUCHES)
        }
        // Called under the synchronizer mutex: a pending refresh cannot restore removed entries.
        configuration.replaceVerifiedDirectory(emptyMap()).getOrThrow()
        lastVerified = null
        trustedPublicKey = null
        stalePlanesByBaseUrl = emptyMap()
        vouchesByVoucher = emptyMap()
        vouchedPlanes = emptyList()
        loaded = true
    }

    private suspend fun applyRestored(payload: DirectoryPayloadDto) {
        val retainedStalePlanes = pruneStalePlanes(payload, stalePlanesByBaseUrl)
        val restoredVouchedPlanes = vouchedPlanes(payload)
        configuration.replaceVerifiedDirectory(
            rootsByBaseUrl = mergedRoots(payload, restoredVouchedPlanes, retainedStalePlanes),
            staleBaseUrls = retainedStalePlanes.keys,
            vouchedBaseUrls = restoredVouchedPlanes.mapTo(mutableSetOf()) { it.plane.baseUrl }
        ).getOrThrow()
        if (retainedStalePlanes != stalePlanesByBaseUrl) {
            persistStalePlanes(retainedStalePlanes)
        }
        stalePlanesByBaseUrl = retainedStalePlanes
        vouchedPlanes = restoredVouchedPlanes
        lastVerified = payload
    }

    private suspend fun applyVouches(payload: DirectoryPayloadDto) {
        val nextVouchedPlanes = vouchedPlanes(payload)
        if (nextVouchedPlanes == vouchedPlanes) return
        configuration.replaceVerifiedDirectory(
            rootsByBaseUrl = mergedRoots(payload, nextVouchedPlanes, stalePlanesByBaseUrl),
            staleBaseUrls = stalePlanesByBaseUrl.keys,
            vouchedBaseUrls = nextVouchedPlanes.mapTo(mutableSetOf()) { it.plane.baseUrl }
        ).getOrThrow()
        vouchedPlanes = nextVouchedPlanes
        logger.info { "Control Planes added by vouches: ${nextVouchedPlanes.joinToString { it.plane.baseUrl }}" }
    }

    private suspend fun vouchedPlanes(payload: DirectoryPayloadDto): List<VouchedControlPlaneDto> =
        controlPlaneVouchVerifier.vouchedPlanes(
            directoryPlanes = payload.controlPlanes.map { plane ->
                TrustedControlPlaneDto(plane.controlPlaneId, plane.baseUrl, plane.publicKey)
            },
            revokedControlPlaneIds = payload.revokedControlPlaneIds.toSet(),
            vouches = vouchesByVoucher.values.flatten(),
            now = now()
        )

    private fun nextStalePlanes(payload: DirectoryPayloadDto): Map<String, StaleDirectoryPlaneDto> {
        val currentUrls = payload.controlPlanes.mapTo(mutableSetOf(), DirectoryPlaneDto::baseUrl)
        val revokedIds = payload.revokedControlPlaneIds.toSet()
        val timestamp = now()
        val next = pruneStalePlanes(payload, stalePlanesByBaseUrl).toMutableMap()

        // Only entries previously authenticated by the signed Directory can
        // enter the grace period. Manual Control Planes live in a different
        // store and are deliberately not considered here.
        lastVerified?.controlPlanes.orEmpty().forEach { previous ->
            if (
                previous.baseUrl !in currentUrls &&
                previous.controlPlaneId !in revokedIds &&
                previous.baseUrl !in next
            ) {
                next[previous.baseUrl] =
                    StaleDirectoryPlaneDto(
                        baseUrl = previous.baseUrl,
                        controlPlaneId = previous.controlPlaneId,
                        staleSinceEpochMilliseconds = timestamp
                    )
            }
        }
        return next
    }

    private fun pruneStalePlanes(
        payload: DirectoryPayloadDto,
        candidates: Map<String, StaleDirectoryPlaneDto>
    ): Map<String, StaleDirectoryPlaneDto> {
        val currentUrls = payload.controlPlanes.mapTo(mutableSetOf(), DirectoryPlaneDto::baseUrl)
        val revokedIds = payload.revokedControlPlaneIds.toSet()
        val timestamp = now()
        return candidates.filterValues { stale ->
            stale.baseUrl !in currentUrls &&
                stale.controlPlaneId !in revokedIds &&
                !isGraceExpired(stale.staleSinceEpochMilliseconds, timestamp)
        }
    }

    private fun mergedRoots(
        payload: DirectoryPayloadDto,
        vouched: List<VouchedControlPlaneDto>,
        stalePlanes: Map<String, StaleDirectoryPlaneDto>
    ): Map<String, String> = buildMap {
        // Fresh signed entries always come first, then the vouched ones. Retained stale entries are a
        // fallback only and must not outrank an endpoint from the latest snapshot.
        payload.controlPlanes.forEach { plane -> put(plane.baseUrl, plane.controlPlaneId) }
        vouched.forEach { entry -> getOrPut(entry.plane.baseUrl) { entry.plane.controlPlaneId } }
        stalePlanes.values
            .sortedBy(StaleDirectoryPlaneDto::staleSinceEpochMilliseconds)
            .forEach { stale -> getOrPut(stale.baseUrl) { stale.controlPlaneId } }
    }

    private fun decodeStalePlanes(encoded: String?): Map<String, StaleDirectoryPlaneDto> {
        if (encoded.isNullOrBlank()) return emptyMap()
        return safeCall(logFailure = false) {
            json.decodeFromString<List<StaleDirectoryPlaneDto>>(encoded)
                .filter { stale ->
                    stale.baseUrl.startsWith("https://") &&
                        CONTROL_PLANE_ID.matches(stale.controlPlaneId) &&
                        stale.staleSinceEpochMilliseconds >= 0L
                }
                .associateBy(StaleDirectoryPlaneDto::baseUrl)
        }.getOrElse { error ->
            logger.warn { "Ignoring invalid stale Control Plane cache: ${error.message}" }
            emptyMap()
        }
    }

    private fun decodeVouches(encoded: String?): Map<String, List<ControlPlaneVouchDto>> {
        if (encoded.isNullOrBlank()) return emptyMap()
        return safeCall(logFailure = false) { json.decodeFromString<Map<String, List<ControlPlaneVouchDto>>>(encoded) }
            .getOrElse { error ->
                logger.warn { "Ignoring invalid cached Control Plane vouches: ${error.message}" }
                emptyMap()
            }
    }

    private suspend fun persistStalePlanes(stalePlanes: Map<String, StaleDirectoryPlaneDto>) {
        dataStore.edit {
            if (stalePlanes.isEmpty()) {
                removeString(KEY_STALE_DISCOVERED_PLANES)
            } else {
                putString(
                    KEY_STALE_DISCOVERED_PLANES,
                    json.encodeToString(stalePlanes.values.toList())
                )
            }
        }
    }

    private fun isGraceExpired(staleSince: Long, currentTime: Long): Boolean =
        currentTime > staleSince && currentTime - staleSince > DISCOVERED_STALE_GRACE_MILLISECONDS

    private fun checkNoRollback(next: DirectoryPayloadDto) {
        val previous = lastVerified ?: return
        require(next.version >= previous.version) { "Control Plane directory version rollback" }
        if (next.version == previous.version) {
            require(
                next.controlPlanes == previous.controlPlanes &&
                    next.revokedControlPlaneIds == previous.revokedControlPlaneIds
            ) { "Directory contents changed without incrementing version" }
        }
        require(next.revokedControlPlaneIds.containsAll(previous.revokedControlPlaneIds)) {
            "A previously revoked Control Plane identity was silently reinstated"
        }
    }

    private companion object {
        const val KEY_SIGNED_ENVELOPE = "transport.control_plane.signed_directory_envelope_v1"
        const val KEY_STALE_DISCOVERED_PLANES = "transport.control_plane.stale_discovered_planes_v1"
        const val KEY_VOUCHES = "transport.control_plane.vouches_v1"
        const val DISCOVERED_STALE_GRACE_MILLISECONDS = 24L * 60L * 60L * 1_000L
        val CONTROL_PLANE_ID = Regex("^[0-9a-f]{64}$")
    }
}

@Suppress("UnsafeOptInUsageError")
@Serializable
private data class StaleDirectoryPlaneDto(
    val baseUrl: String,
    val controlPlaneId: String,
    val staleSinceEpochMilliseconds: Long
)

/** The pinned Directory signing key (base64url X.509 DER Ed25519); the phone verifier's keys are certified with it. */
internal const val KEY_TRUSTED_DIRECTORY_PUBLIC_KEY = "transport.control_plane.trusted_directory_public_key_v1"
