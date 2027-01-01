package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.data.dto.SignedNodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.engine.NodeDirectoryVerifier
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

internal class SignedDirectoryControlPlaneCandidateRemoteDataSource(
    private val nodeDirectoryRemoteDataSource: NodeDirectoryRemoteDataSource,
    private val json: Json,
    private val nodeDirectoryVerifier: NodeDirectoryVerifier,
    private val transportConfigDto: TransportConfigDto
) : ControlPlaneCandidateRemoteDataSource {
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
            transportConfigDto.trustedRegistryRootNodeId
                ?: nodeDirectoryVerifier.rootNodeId(signedDirectory).getOrThrow()
        nodeDirectoryVerifier
            .verify(
                signedDirectory = signedDirectory,
                trustedRootNodeId = trustedRootNodeId,
                supportedProtocolVersion = transportConfigDto.supportedProtocolVersion,
                nowEpochMilliseconds = SystemClock.nowEpochMilliseconds()
            ).getOrThrow()
    }

    private companion object {
        const val VERIFICATION_TIMEOUT_MILLISECONDS = 5_000L
    }
}
