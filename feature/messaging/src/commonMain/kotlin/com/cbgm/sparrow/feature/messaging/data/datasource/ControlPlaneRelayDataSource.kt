package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.data.dto.RelayRequirementDto
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import io.ktor.http.Url

/** Which of the app's Control Plane requests must, may or must not go through the relays ([OnionRelayEngineDataSource]). */
internal class ControlPlaneRelayDataSource(
    private val transportConfigDto: TransportConfigDto,
    private val controlPlaneConfiguration: ControlPlaneLocalDataSource,
    private val nodeDirectoryCacheDataSource: NodeDirectoryCacheDataSource
) {
    suspend fun requirement(url: Url): RelayRequirementDto {
        val path = url.encodedPath
        return when {
            // A phone alias or phone token with the app's address is exactly what the relays keep apart.
            path.endsWith(ALIAS_CLAIMS_PATH) || path.endsWith(INVITATION_ROUTES_PATH) || path.startsWith(PHONE_ATTESTATIONS_PATH) ->
                RelayRequirementDto.ROUTE_ONLY
            path.endsWith(NODES_PATH) && trustedRoot(url.toString().substringBefore(NODES_PATH)) == null ->
                RelayRequirementDto.DIRECT

            else -> RelayRequirementDto.ROUTE_PREFERRED
        }
    }

    /** The registry root the node directory of [baseUrl] must be signed under, or null before it is pinned. */
    suspend fun trustedRoot(baseUrl: String): String? =
        transportConfigDto.trustedRegistryRootNodeId
            ?: controlPlaneConfiguration.verifiedDirectoryRootId(baseUrl)
            ?: nodeDirectoryCacheDataSource.read()?.let { cached ->
                cached.trustedRootFor(baseUrl)
                    ?: cached.trustedRootNodeId.takeIf { cached.sourceControlPlaneBaseUrl == baseUrl }
            }

    private companion object {
        const val NODES_PATH = "/v1/nodes"
        const val ALIAS_CLAIMS_PATH = "/v1/alias-claims"
        const val INVITATION_ROUTES_PATH = "/v1/invitation-routes"
        const val PHONE_ATTESTATIONS_PATH = "/v1/phone-attestations"
    }
}
