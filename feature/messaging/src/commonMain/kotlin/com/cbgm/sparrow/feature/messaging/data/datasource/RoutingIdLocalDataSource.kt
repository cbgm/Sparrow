package com.cbgm.sparrow.feature.messaging.data.datasource

internal interface RoutingIdLocalDataSource {
    suspend fun getLocalRoutingId(): Result<String>

    suspend fun getLocalBootstrapRoutingId(): Result<String>
}
