package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint
import com.cbgm.sparrow.feature.messaging.domain.repository.NodeEndpointRepository

class ResolveNodeEndpointsUseCase(
    private val repository: NodeEndpointRepository
) {
    suspend operator fun invoke(
        localRoutingId: String,
        forceRefresh: Boolean = false
    ): Result<List<NodeEndpoint>> =
        repository.resolve(localRoutingId = localRoutingId, forceRefresh = forceRefresh)
}
