package com.cbgm.sparrow.feature.messaging.data.datasource

import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json

internal expect fun createPlatformHttpClient(json: Json): HttpClient
