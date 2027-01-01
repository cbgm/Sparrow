package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.ControlPlaneEndpoint
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

internal class ControlPlaneHealthRemoteDataSource(
    private val httpClient: HttpClient
) {
    suspend fun isAvailable(endpoint: ControlPlaneEndpoint): Boolean =
        safeSuspendCall(logFailure = false) {
            withTimeoutOrNull(HEALTH_TIMEOUT) {
                httpClient.get("${endpoint.baseUrl}/health/registry").status.value in MIN_SUCCESS_STATUS..MAX_SUCCESS_STATUS
            } ?: false
        }.getOrDefault(false)

    private companion object {
        // The check goes through two relays like every Control Plane request; a shorter limit marked working
        // Control Planes unreachable while messages still went through.
        val HEALTH_TIMEOUT = 10.seconds
        const val MIN_SUCCESS_STATUS = 200
        const val MAX_SUCCESS_STATUS = 299
    }
}
