package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.data.connection.TransportConfig
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.data.directory.SignedNodeDirectoryDto
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

internal interface ControlPlaneCandidateVerifier {
    suspend fun verify(baseUrl: String): Result<Unit>
}

internal class SignedDirectoryControlPlaneCandidateVerifier(
    private val nodeDirectoryRemoteDataSource: NodeDirectoryRemoteDataSource,
    private val json: Json,
    private val verifier: NodeDirectoryVerifier,
    private val transportConfig: TransportConfig
) : ControlPlaneCandidateVerifier {
    override suspend fun verify(baseUrl: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            withTimeoutOrNull(VERIFICATION_TIMEOUT_MILLISECONDS.milliseconds) {
                verifySignedDirectory(baseUrl)
            } ?: error("Control Plane directory verification timed out")
        }

    private suspend fun verifySignedDirectory(baseUrl: String) {
        val encodedDirectory = nodeDirectoryRemoteDataSource.fetch(baseUrl).getOrThrow()
        val signedDirectory = json.decodeFromString<SignedNodeDirectoryDto>(encodedDirectory)
        val trustedRootNodeId =
            transportConfig.trustedRegistryRootNodeId
                ?: verifier.rootNodeId(signedDirectory).getOrThrow()
        verifier
            .verify(
                signedDirectory = signedDirectory,
                trustedRootNodeId = trustedRootNodeId,
                supportedProtocolVersion = transportConfig.supportedProtocolVersion,
                nowEpochMilliseconds = SystemClock.nowEpochMilliseconds()
            ).getOrThrow()
    }

    private companion object {
        const val VERIFICATION_TIMEOUT_MILLISECONDS = 5_000L
    }
}
