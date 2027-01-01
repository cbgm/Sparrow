package com.cbgm.sparrow.feature.messaging.data.mapper

/** `wss://host/v1/gateway` → `wss://host/v1/circuit`. */
internal fun circuitUrl(clientEndpoint: String): String? {
    val scheme = clientEndpoint.substringBefore("://", missingDelimiterValue = "").takeIf { it == "wss" || it == "ws" }
    val authority = clientEndpoint.substringAfter("://").substringBefore('/').substringBefore('?')
    return scheme?.let { authority.takeIf(String::isNotBlank)?.let { host -> "$it://$host/v1/circuit" } }
}

/** `wss://host/v1/gateway` → `https://host/v1/relay`. */
internal fun relayUrl(clientEndpoint: String): String? {
    val scheme =
        when {
            clientEndpoint.startsWith("wss://") -> "https://"
            clientEndpoint.startsWith("ws://") -> "http://"
            else -> return null
        }
    val authority = clientEndpoint.substringAfter("://").substringBefore('/').substringBefore('?')
    return authority.takeIf(String::isNotBlank)?.let { host -> "$scheme$host/v1/relay" }
}
