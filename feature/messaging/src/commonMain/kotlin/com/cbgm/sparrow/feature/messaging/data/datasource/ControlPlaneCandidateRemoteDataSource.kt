package com.cbgm.sparrow.feature.messaging.data.datasource

internal interface ControlPlaneCandidateRemoteDataSource {
    suspend fun verify(baseUrl: String): Result<Unit>
}
