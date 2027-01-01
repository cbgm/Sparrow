package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.repository.RoutingIdRepository

internal class RoutingIdRepositoryImpl(
    private val localDataSource: RoutingIdLocalDataSource
) : RoutingIdRepository {
    override suspend fun getLocalRoutingId(): Result<String> = localDataSource.getLocalRoutingId()

    override suspend fun getLocalBootstrapRoutingId(): Result<String> = localDataSource.getLocalBootstrapRoutingId()
}
