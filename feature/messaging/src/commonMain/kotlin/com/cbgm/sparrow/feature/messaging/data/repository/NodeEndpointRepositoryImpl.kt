package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint
import com.cbgm.sparrow.feature.messaging.domain.repository.NodeEndpointRepository

internal class NodeEndpointRepositoryImpl(
    private val remoteDataSource: NodeEndpointRemoteDataSource
) : NodeEndpointRepository {
    override suspend fun resolve(
        localRoutingId: String,
        forceRefresh: Boolean
    ): Result<List<NodeEndpoint>> = remoteDataSource.resolve(localRoutingId, forceRefresh)

    override suspend fun resolveCached(localRoutingId: String): Result<List<NodeEndpoint>?> = remoteDataSource.resolveCached(localRoutingId)
}
