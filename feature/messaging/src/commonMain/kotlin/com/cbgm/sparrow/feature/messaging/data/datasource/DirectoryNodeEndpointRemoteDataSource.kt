package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.data.dto.CachedNodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.SignedNodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.engine.ControlPlaneDirectorySynchronizer
import com.cbgm.sparrow.feature.messaging.data.engine.NodeDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.data.engine.NodeEndpointSelector
import com.cbgm.sparrow.feature.messaging.domain.model.ControlPlaneEndpoint
import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

internal class DirectoryNodeEndpointRemoteDataSource(
    private val source: NodeDirectoryRemoteDataSource,
    private val json: Json,
    private val nodeDirectoryCacheDataSource: NodeDirectoryCacheDataSource,
    private val nodeDirectoryVerifier: NodeDirectoryVerifier,
    private val transportConfigDto: TransportConfigDto,
    private val controlPlaneConfiguration: ControlPlaneLocalDataSource,
    private val nodeEndpointSelector: NodeEndpointSelector,
    private val controlPlaneDirectorySynchronizer: ControlPlaneDirectorySynchronizer? = null,
    private val now: () -> Long = SystemClock::nowEpochMilliseconds,
    private val preferences: TransportPreferencesLocalDataSource? = null
) : NodeEndpointRemoteDataSource {
    private val logger = SparrowLog.withTag("DirectoryNodeEndpointRemoteDataSource")
    private val resolutionMutex = Mutex()
    private var lastDirectoryRecoveryAttemptEpochMilliseconds = 0L

    override suspend fun resolve(
        localRoutingId: String,
        forceRefresh: Boolean
    ): Result<List<NodeEndpoint>> =
        safeSuspendCall(logFailure = false) {
            require(localRoutingId.isNotBlank()) {
                "Local routing ID must not be blank"
            }

            resolutionMutex.withLock {
                resolveRegistry(
                    localRoutingId = localRoutingId,
                    forceRefresh = forceRefresh
                )
            }
        }

    // Accepts the cached directory only while its signature verifies and it is within its own
    // validity plus the existing grace period (the same rule as the offline fallback). Trust in
    // old directories is not extended; beyond that window callers must fetch a fresh one.
    override suspend fun resolveCached(localRoutingId: String): Result<List<NodeEndpoint>?> =
        safeSuspendCall(logFailure = false) {
            require(localRoutingId.isNotBlank()) {
                "Local routing ID must not be blank"
            }

            resolutionMutex.withLock {
                val cached = nodeDirectoryCacheDataSource.read()
                val cachedDirectory = cached?.decode()
                val trustedRootNodeId = transportConfigDto.trustedRegistryRootNodeId ?: cached?.trustedRootForSource()
                if (cachedDirectory == null || trustedRootNodeId == null || !isCachedSourceConfigured(cached)) {
                    return@withLock null
                }
                nodeDirectoryVerifier
                    .verify(
                        signedDirectory = cachedDirectory,
                        trustedRootNodeId = trustedRootNodeId,
                        supportedProtocolVersion = transportConfigDto.supportedProtocolVersion,
                        nowEpochMilliseconds = now(),
                        allowDirectoryExpiredUntilEpochMilliseconds =
                            cachedDirectory.directory.validUntilEpochMilliseconds +
                                transportConfigDto.cachedDirectoryGraceMilliseconds,
                        descriptorExpiryGraceMilliseconds = transportConfigDto.cachedDirectoryGraceMilliseconds
                    ).getOrNull() ?: return@withLock null
                nodeEndpointSelector.select(cachedDirectory, localRoutingId, preferredNodeId())
            }
        }

    private suspend fun resolveRegistry(
        localRoutingId: String,
        forceRefresh: Boolean
    ): List<NodeEndpoint> {
        val cached = nodeDirectoryCacheDataSource.read()
        val cachedDirectory = cached?.decode()
        val currentTime = now()
        val trustedRootNodeId =
            transportConfigDto.trustedRegistryRootNodeId ?: cached?.trustedRootForSource()

        val cachedSourceIsConfigured = isCachedSourceConfigured(cached)
        if (
            !forceRefresh && cachedSourceIsConfigured &&
            isReusable(cachedDirectory, trustedRootNodeId, currentTime)
        ) {
            return nodeEndpointSelector.select(checkNotNull(cachedDirectory), localRoutingId, preferredNodeId())
        }

        val selectedDirectory =
            fetchConfiguredDirectory(
                cached = cached,
                currentTime = currentTime
            ).getOrElse { remoteError ->
                if (!cachedSourceIsConfigured) throw remoteError
                cachedFallback(
                    cachedDirectory = cachedDirectory,
                    trustedRootNodeId = trustedRootNodeId,
                    currentTime = currentTime,
                    remoteError = remoteError
                )
            }
        return nodeEndpointSelector.select(selectedDirectory, localRoutingId, preferredNodeId())
    }

    private suspend fun preferredNodeId(): String? = preferences?.observePreferredNode()?.first()

    // Never keep selecting nodes from an endpoint removed from configuration.
    // Older cache entries do not record their source; preserve their short-lived
    // fallback until we can associate a verified response with an endpoint.
    private fun isCachedSourceConfigured(cached: CachedNodeDirectoryDto?): Boolean =
        cached?.sourceControlPlaneBaseUrl?.let { source ->
            controlPlaneConfiguration.endpoints.value.any { it.baseUrl == source } &&
                (
                    source in controlPlaneConfiguration.manualBaseUrls.value ||
                        controlPlaneConfiguration.verifiedDirectoryRootId(source) == cached.trustedRootForSource()
                )
        } ?: (
            controlPlaneConfiguration.manualBaseUrls.value.isNotEmpty() &&
                controlPlaneConfiguration.directoryUrl.value == null
        )

    private suspend fun fetchConfiguredDirectory(
        cached: CachedNodeDirectoryDto?,
        currentTime: Long
    ): Result<SignedNodeDirectoryDto> {
        val beforeRefresh = controlPlaneConfiguration.endpoints.value.map { it.baseUrl }
        val initialResult = fetchFromCurrentControlPlanes(cached, currentTime)
        if (initialResult.isSuccess) return initialResult

        val synchronizer = controlPlaneDirectorySynchronizer ?: return initialResult
        if (controlPlaneConfiguration.directoryUrl.value == null) return initialResult
        if (currentTime - lastDirectoryRecoveryAttemptEpochMilliseconds < DIRECTORY_RECOVERY_RETRY_MILLISECONDS) {
            return initialResult
        }

        lastDirectoryRecoveryAttemptEpochMilliseconds = currentTime
        val refreshResult = synchronizer.refresh()
        if (refreshResult.isFailure) {
            val error = refreshResult.exceptionOrNull()
            if (error is CancellationException && error !is TimeoutCancellationException) throw error
            logger.debug {
                "Signed Control Plane directory refresh did not recover node discovery: " +
                    (error?.message ?: error?.let { it::class.simpleName } ?: "unknown error")
            }
            return initialResult
        }

        val afterRefresh = controlPlaneConfiguration.endpoints.value.map { it.baseUrl }
        if (afterRefresh == beforeRefresh) return initialResult

        logger.info {
            "Signed Control Plane directory replaced stale discovery endpoints; retrying node discovery"
        }
        return fetchFromCurrentControlPlanes(cached, now())
    }

    private suspend fun fetchFromCurrentControlPlanes(
        cached: CachedNodeDirectoryDto?,
        currentTime: Long
    ): Result<SignedNodeDirectoryDto> {
        var lastError: Throwable? = null

        controlPlaneConfiguration.orderedEndpoints().forEach { endpoint ->
            val result =
                try {
                    // A dead registry must not consume the entire connection attempt
                    // when another Control Plane is reachable.
                    withTimeout(CONTROL_PLANE_FETCH_TIMEOUT_MILLISECONDS.milliseconds) {
                        fetchAndCache(
                            endpoint = endpoint,
                            cached = cached,
                            currentTime = currentTime
                        )
                    }
                } catch (error: TimeoutCancellationException) {
                    Result.failure(error)
                }
            result.onSuccess { directory ->
                controlPlaneConfiguration.markAvailable(endpoint)
                controlPlaneConfiguration.markActive(endpoint)
                return Result.success(directory)
            }.onFailure { error ->
                if (error is CancellationException && error !is TimeoutCancellationException) {
                    throw error
                }
                controlPlaneConfiguration.markUnreachable(endpoint)
                lastError = error
                logger.debug {
                    "Control Plane ${endpoint.baseUrl} unavailable for node discovery: " +
                        (error.message ?: error::class.simpleName)
                }
            }
        }

        return Result.failure(
            lastError ?: IllegalStateException("No control plane is configured")
        )
    }

    private suspend fun isReusable(
        cachedDirectory: SignedNodeDirectoryDto?,
        trustedRootNodeId: String?,
        currentTime: Long
    ): Boolean {
        if (cachedDirectory == null || trustedRootNodeId == null) {
            return false
        }
        val cacheAge = currentTime - cachedDirectory.directory.generatedAtEpochMilliseconds
        return cacheAge < transportConfigDto.directoryRefreshIntervalMilliseconds &&
            nodeDirectoryVerifier
                .verify(
                    signedDirectory = cachedDirectory,
                    trustedRootNodeId = trustedRootNodeId,
                    supportedProtocolVersion = transportConfigDto.supportedProtocolVersion,
                    nowEpochMilliseconds = currentTime
                ).isSuccess
    }

    private suspend fun fetchAndCache(
        endpoint: ControlPlaneEndpoint,
        cached: CachedNodeDirectoryDto?,
        currentTime: Long
    ): Result<SignedNodeDirectoryDto> =
        source.fetch(endpoint.baseUrl).mapCatching { encodedDirectory ->
            val remoteDirectory = json.decodeFromString<SignedNodeDirectoryDto>(encodedDirectory)
            val rootNodeId = trustedRoot(endpoint, remoteDirectory, cached)
            nodeDirectoryVerifier
                .verify(
                    signedDirectory = remoteDirectory,
                    trustedRootNodeId = rootNodeId,
                    supportedProtocolVersion = transportConfigDto.supportedProtocolVersion,
                    nowEpochMilliseconds = currentTime
                ).getOrThrow()
            cacheVerifiedDirectory(endpoint, remoteDirectory, rootNodeId, cached)
            remoteDirectory
        }

    private fun trustedRoot(
        endpoint: ControlPlaneEndpoint,
        remoteDirectory: SignedNodeDirectoryDto,
        cached: CachedNodeDirectoryDto?
    ): String {
        // A root pinned for Control Plane A must not be applied to Control Plane B.
        // The previous implementation used one cached root globally; switching to
        // another independently signed plane then failed until the app was reinstalled.
        val directoryRoot = controlPlaneConfiguration.verifiedDirectoryRootId(endpoint.baseUrl)
        // An explicit/manual CP keeps its existing trust behavior. Dynamically
        // discovered CPs MUST match the directory's signed root ID, not TOFU.
        if (endpoint.baseUrl !in controlPlaneConfiguration.manualBaseUrls.value &&
            endpoint.baseUrl in controlPlaneConfiguration.directoryBaseUrls.value &&
            controlPlaneConfiguration.directoryUrl.value != null
        ) {
            require(directoryRoot != null) { "Discovered Control Plane has no verified identity" }
            require(
                transportConfigDto.trustedRegistryRootNodeId == null ||
                    transportConfigDto.trustedRegistryRootNodeId == directoryRoot
            ) { "Control Plane identity conflicts with explicitly pinned root" }
            val remoteRoot = nodeDirectoryVerifier.rootNodeId(remoteDirectory).getOrThrow()
            require(remoteRoot == directoryRoot) { "Discovered Control Plane signing root does not match directory" }
            val previousRoot = cached?.trustedRootFor(endpoint.baseUrl)
            require(previousRoot == null || previousRoot == directoryRoot) {
                "Previously pinned Control Plane identity differs from directory listing"
            }
            return directoryRoot
        }
        transportConfigDto.trustedRegistryRootNodeId?.let { return it }
        val previousRoot =
            cached?.trustedRootFor(endpoint.baseUrl)
                ?: cached?.takeIf { it.sourceControlPlaneBaseUrl == endpoint.baseUrl }
                    ?.trustedRootNodeId
        if (previousRoot != null) {
            // A manually configured HTTPS address is already authenticated by TLS.
            // In the default (TOFU) mode, a fresh installation at that same address
            // may legitimately have a new registry signing root. The replacement is
            // only persisted AFTER the complete new directory passes verification.
            // A hard-pinned root is handled above and can never be replaced here.
            val remoteRoot = nodeDirectoryVerifier.rootNodeId(remoteDirectory).getOrThrow()
            if (previousRoot == remoteRoot) return previousRoot
            if (
                endpoint.baseUrl.startsWith("https://") &&
                endpoint.baseUrl in controlPlaneConfiguration.manualBaseUrls.value
            ) {
                logger.warn {
                    "Registry signing root changed at configured HTTPS Control Plane " +
                        "${endpoint.baseUrl}; verifying fresh directory and updating " +
                        "endpoint-scoped trust after successful verification"
                }
                return remoteRoot
            }
            return previousRoot
        }

        val remoteRoot = nodeDirectoryVerifier.rootNodeId(remoteDirectory).getOrThrow()
        // Legacy caches lack source provenance. Keep their root when it matches,
        // but do not incorrectly bind A's root to a different Control Plane B.
        if (cached?.sourceControlPlaneBaseUrl == null &&
            cached?.trustedRootNodeId == remoteRoot
        ) {
            return cached.trustedRootNodeId
        }
        logger.warn {
            "Trusting registry root $remoteRoot for ${endpoint.baseUrl} on first use; " +
                "configure a trusted root for production"
        }
        return remoteRoot
    }

    private suspend fun cacheVerifiedDirectory(
        endpoint: ControlPlaneEndpoint,
        remoteDirectory: SignedNodeDirectoryDto,
        rootNodeId: String,
        previous: CachedNodeDirectoryDto?
    ) {
        safeSuspendCall(logFailure = false) {
            // Persist the endpoint/root binding ONLY after signature verification.
            // Carry forward the root of older source-aware cache records, too.
            val trustedRoots = previous?.trustedRootsByControlPlane.orEmpty().toMutableMap()
            previous?.sourceControlPlaneBaseUrl?.let { source ->
                // An explicitly removed/replaced server is deliberately not a
                // valid root source. Do not re-persist its former trust under
                // the synthetic cache-invalidation marker.
                if (!source.startsWith("removed:") && source !in trustedRoots) {
                    trustedRoots[source] = previous.trustedRootNodeId
                }
            }
            trustedRoots[endpoint.baseUrl] = rootNodeId
            nodeDirectoryCacheDataSource.write(
                CachedNodeDirectoryDto(
                    encodedDirectory = json.encodeToString(remoteDirectory),
                    trustedRootNodeId = rootNodeId,
                    sourceControlPlaneBaseUrl = endpoint.baseUrl,
                    trustedRootsByControlPlane = trustedRoots
                )
            )
        }.onFailure { error ->
            if (error is CancellationException) throw error
            logger.error(error) { "Signed node directory could not be cached" }
        }
    }

    private suspend fun cachedFallback(
        cachedDirectory: SignedNodeDirectoryDto?,
        trustedRootNodeId: String?,
        currentTime: Long,
        remoteError: Throwable
    ): SignedNodeDirectoryDto {
        val fallbackDirectory = cachedDirectory ?: throw remoteError
        val fallbackRootNodeId = trustedRootNodeId ?: throw remoteError
        val cacheExpiry =
            fallbackDirectory.directory.validUntilEpochMilliseconds +
                transportConfigDto.cachedDirectoryGraceMilliseconds

        nodeDirectoryVerifier
            .verify(
                signedDirectory = fallbackDirectory,
                trustedRootNodeId = fallbackRootNodeId,
                supportedProtocolVersion = transportConfigDto.supportedProtocolVersion,
                nowEpochMilliseconds = currentTime,
                allowDirectoryExpiredUntilEpochMilliseconds = cacheExpiry,
                descriptorExpiryGraceMilliseconds = transportConfigDto.cachedDirectoryGraceMilliseconds
            ).getOrElse { throw remoteError }

        logger.warn {
            "All configured control planes are unavailable; using the last valid signed directory"
        }
        return fallbackDirectory
    }

    private companion object {
        const val CONTROL_PLANE_FETCH_TIMEOUT_MILLISECONDS = 5_000L
        const val DIRECTORY_RECOVERY_RETRY_MILLISECONDS = 10_000L
    }

    private fun CachedNodeDirectoryDto.decode(): SignedNodeDirectoryDto? =
        safeCall(logFailure = false) {
            json.decodeFromString<SignedNodeDirectoryDto>(encodedDirectory)
        }.getOrNull()
}
