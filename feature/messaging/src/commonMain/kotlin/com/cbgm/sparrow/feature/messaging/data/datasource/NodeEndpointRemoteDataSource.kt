package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint

internal interface NodeEndpointRemoteDataSource {
    suspend fun resolve(
        localRoutingId: String,
        forceRefresh: Boolean = false
    ): Result<List<NodeEndpoint>>

    // Endpoints from the cached signed directory without any network request, or null when no
    // usable cache exists. Used to connect immediately while a fresh directory is fetched.
    suspend fun resolveCached(localRoutingId: String): Result<List<NodeEndpoint>?> = Result.success(null)
}
