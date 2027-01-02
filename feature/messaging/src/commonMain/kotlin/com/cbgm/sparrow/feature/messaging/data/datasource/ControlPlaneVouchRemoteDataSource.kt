package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchDto
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchesDto
import com.cbgm.sparrow.feature.messaging.data.engine.ControlPlaneVouchVerifier
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

/**
 * Downloads the vouches a Control Plane publishes at `/v1/control-plane-vouches`, through the relays like every
 * Control Plane request. Network and wire format only; [ControlPlaneVouchVerifier] decides what they are worth.
 */
internal class ControlPlaneVouchRemoteDataSource(
    private val httpClient: HttpClient,
    private val json: Json
) {
    /** The vouches of the Control Plane at [baseUrl]; none when it publishes none (HTTP 404). */
    suspend fun fetch(baseUrl: String): Result<List<ControlPlaneVouchDto>> =
        safeSuspendCall(logFailure = false) {
            // A timeout is a failure, so the vouches known from before stay; only a 404 means "publishes none".
            val body =
                withTimeoutOrNull(REQUEST_TIMEOUT_MILLISECONDS.milliseconds) {
                    val response = httpClient.get("$baseUrl/v1/control-plane-vouches")
                    when {
                        response.status == HttpStatusCode.NotFound -> ""
                        response.status.isSuccess() -> response.bodyAsText()
                        else -> error("Control Plane vouches returned HTTP ${response.status.value}")
                    }
                } ?: error("Control Plane vouches timed out")
            if (body.isEmpty()) return@safeSuspendCall emptyList()
            require(body.encodeToByteArray().size <= MAX_DOCUMENT_BYTES) { "Control Plane vouches are too large" }
            val document = json.decodeFromString<ControlPlaneVouchesDto>(body)
            require(document.protocol == ControlPlaneVouchVerifier.VOUCHES_PROTOCOL) { "Unsupported vouches protocol" }
            require(document.vouches.size <= MAX_VOUCHES) { "Too many Control Plane vouches" }
            document.vouches
        }

    private companion object {
        const val REQUEST_TIMEOUT_MILLISECONDS = 15_000L
        const val MAX_DOCUMENT_BYTES = 64 * 1024
        const val MAX_VOUCHES = 32
    }
}
