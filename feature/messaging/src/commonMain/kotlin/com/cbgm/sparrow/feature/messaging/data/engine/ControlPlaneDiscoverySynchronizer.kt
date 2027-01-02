package com.cbgm.sparrow.feature.messaging.data.engine

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneCandidateRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeControlPlaneDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.ControlPlaneEndpoint

internal class ControlPlaneDiscoverySynchronizer(
    private val source: NodeControlPlaneDirectoryRemoteDataSource,
    private val controlPlaneCandidateRemoteDataSource: ControlPlaneCandidateRemoteDataSource,
    private val configuration: ControlPlaneLocalDataSource
) {
    private val logger = SparrowLog.withTag("ControlPlaneDiscovery")

    suspend fun refreshFromNode(websocketUrl: String): Result<Int> =
        safeSuspendCall(logFailure = false) {
            if (configuration.directoryUrl.value != null) {
                // Signed-directory publication is the sole authority for dynamic
                // endpoint enrollment/revocation. Node hints cannot bypass it.
                return@safeSuspendCall 0
            }
            val candidates = source.fetch(websocketUrl).getOrThrow().normalizedCandidates()
            val verified = verifyCandidates(candidates)
            check(verified.isNotEmpty()) {
                "Node did not advertise a trusted control plane"
            }
            configuration.mergeDirectory(verified).getOrThrow()
            verified.size
        }

    private suspend fun verifyCandidates(candidates: List<String>): List<String> {
        val verified = mutableListOf<String>()
        candidates.forEach { candidate ->
            controlPlaneCandidateRemoteDataSource.verify(candidate).fold(
                onSuccess = { verified += candidate },
                onFailure = { error -> logRejectedCandidate(candidate, error) }
            )
        }
        return verified
    }

    private fun logRejectedCandidate(
        candidate: String,
        error: Throwable
    ) {
        logger.warn { "Ignoring untrusted control plane $candidate: ${error.message ?: error::class.simpleName}" }
    }

    private fun List<String>.normalizedCandidates(): List<String> =
        asSequence()
            .mapNotNull(::normalizeCandidate)
            .distinct()
            .take(MAXIMUM_CONTROL_PLANES)
            .toList()

    private fun normalizeCandidate(value: String): String? =
        safeCall(logFailure = false) {
            val normalized = value.trim().trimEnd('/')
            require(
                normalized.startsWith("http://") || normalized.startsWith("https://")
            ) {
                "Control-plane URL must use http:// or https://"
            }
            ControlPlaneEndpoint(normalized).baseUrl
        }.getOrNull()

    private companion object {
        const val MAXIMUM_CONTROL_PLANES = 16
    }
}
