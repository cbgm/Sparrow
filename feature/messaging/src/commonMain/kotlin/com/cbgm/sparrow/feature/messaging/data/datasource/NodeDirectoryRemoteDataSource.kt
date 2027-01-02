package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

internal interface NodeDirectoryRemoteDataSource {
    suspend fun fetch(registryBaseUrl: String): Result<String>
}

internal class HttpNodeDirectoryRemoteDataSource(
    private val httpClient: HttpClient
) : NodeDirectoryRemoteDataSource {
    override suspend fun fetch(registryBaseUrl: String): Result<String> =
        safeSuspendCall(logFailure = false) {
            httpClient
                .get("${registryBaseUrl.trimEnd('/')}/v1/nodes")
                .bodyAsText()
        }
}
