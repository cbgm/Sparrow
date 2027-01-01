package com.cbgm.sparrow.feature.messaging.data.datasource

/** Makes sure relays are known before a request that may only go through them, also before the first connection. */
internal interface RelayDirectoryDataSource {
    suspend fun ensureRelays()
}
