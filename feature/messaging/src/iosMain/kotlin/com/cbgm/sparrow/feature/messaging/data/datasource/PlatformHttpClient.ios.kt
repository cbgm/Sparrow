package com.cbgm.sparrow.feature.messaging.data.datasource

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal actual fun createPlatformHttpClient(json: Json): HttpClient =
    HttpClient(
        Darwin
    ) {
        expectSuccess = true

        install(WebSockets) {
            pingIntervalMillis = 20_000
        }

        install(ContentNegotiation) {
            json(json)
        }
    }
