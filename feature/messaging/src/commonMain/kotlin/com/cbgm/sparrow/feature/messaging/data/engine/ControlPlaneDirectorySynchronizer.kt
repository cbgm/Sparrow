package com.cbgm.sparrow.feature.messaging.data.engine

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneVouchRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.VerifiedControlPlaneDirectoryLocalDataSource
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Coordinates independent signed and unsigned discovery sources; never treats JSON hints as trust pins. After the
 * signed Directory, it asks every trusted Control Plane for its vouches, also while the Directory is unreachable, so
 * Control Planes vouched for by trusted ones are added ([ControlPlaneVouchVerifier]).
 */
internal class ControlPlaneDirectorySynchronizer(
    httpClient: HttpClient,
    private val configuration: ControlPlaneLocalDataSource,
    controlPlaneDirectoryVerifier: ControlPlaneDirectoryVerifier,
    controlPlaneVouchVerifier: ControlPlaneVouchVerifier,
    private val vouchRemote: ControlPlaneVouchRemoteDataSource,
    dataStore: SparrowDataStore,
    json: Json
) {
    private val logger = SparrowLog.withTag("ControlPlaneDirectory")
    private val mutex = Mutex()
    private val remote = ControlPlaneDirectoryRemoteDataSource(httpClient, json)
    private var lastVouchRefresh = 0L
    private val verified =
        VerifiedControlPlaneDirectoryLocalDataSource(
            configuration,
            controlPlaneDirectoryVerifier,
            controlPlaneVouchVerifier,
            dataStore,
            json
        )

    suspend fun restoreCached(): Result<Int> = mutex.withLock {
        safely {
            verified.restore()
            discoveredCount()
        }
    }

    suspend fun refresh(): Result<Int> = mutex.withLock {
        // A failed signed source must not prevent an independent JSON source from refreshing.
        val signed = configuration.directoryUrl.value?.let { synchronize(it, saveUrl = false) }
        if (signed != null) refreshVouches()
        val unsigned = configuration.jsonDirectoryUrl.value?.let { importJson(it) }
        when {
            signed?.isFailure == true && unsigned?.isSuccess != true -> signed
            unsigned?.isFailure == true && signed?.isSuccess != true -> unsigned
            else -> Result.success(discoveredCount())
        }
    }

    suspend fun synchronizeFrom(url: String): Result<Int> = mutex.withLock {
        synchronize(url, saveUrl = true)
    }

    suspend fun importJsonDirectory(url: String): Result<Int> = mutex.withLock {
        importJson(url)
    }

    suspend fun forgetDirectoryTrustOnUserRemoval(): Result<Unit> = mutex.withLock {
        safely { verified.forgetAfterRemoval() }
    }

    private suspend fun synchronize(url: String, saveUrl: Boolean): Result<Int> {
        val result = safely {
            verified.restore()
            verified.accept(remote.fetchSigned(url), saveUrl)
        }
        if (result.isFailure && verified.hasCachedSnapshot) {
            logger.debug {
                "Directory refresh unavailable/rejected; preserving last authenticated snapshot: " +
                    (result.exceptionOrNull()?.message ?: "unknown error")
            }
        }
        return result
    }

    /**
     * At most once per [VOUCH_REFRESH_INTERVAL_MILLISECONDS], since each costs a trip through the relays per Control
     * Plane. A Control Plane that does not answer keeps its earlier vouches; vouching never blocks the refresh.
     */
    private suspend fun refreshVouches() {
        val now = SystemClock.nowEpochMilliseconds()
        if (lastVouchRefresh != 0L && now - lastVouchRefresh < VOUCH_REFRESH_INTERVAL_MILLISECONDS) return
        lastVouchRefresh = now
        val result = safely {
            verified.restore()
            val published = coroutineScope {
                verified.trustedPlanes()
                    .map { plane -> async { plane.controlPlaneId to vouchRemote.fetch(plane.baseUrl).getOrNull() } }
                    .awaitAll()
            }
            verified.acceptVouches(
                published.mapNotNull { (planeId, vouches) -> vouches?.let { planeId to it } }.toMap()
            )
        }
        result.exceptionOrNull()?.let { error -> logger.debug { "Control Plane vouches not updated: ${error.message}" } }
    }

    private suspend fun importJson(url: String): Result<Int> = safely {
        val addresses = remote.fetchJsonAddresses(url)
        configuration.importManual(addresses).getOrThrow()
        addresses.size
    }

    private fun discoveredCount(): Int =
        configuration.directoryBaseUrls.value.size + configuration.jsonDirectoryBaseUrls.value.size

    private suspend fun <T> safely(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: Throwable) {
        // A timeout of an inner request is a failure while the caller is still active;
        // only a genuine cancellation of the caller must propagate.
        val timedOutInside = error is TimeoutCancellationException && currentCoroutineContext().isActive
        if (error is CancellationException && !timedOutInside) throw error
        Result.failure(error)
    }

    private companion object {
        const val VOUCH_REFRESH_INTERVAL_MILLISECONDS = 60L * 60L * 1_000L
    }
}
