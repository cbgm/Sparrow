package com.cbgm.sparrow.feature.messaging.domain.repository

interface RoutingIdRepository {
    suspend fun getLocalRoutingId(): Result<String>

    suspend fun getLocalBootstrapRoutingId(): Result<String>
}
