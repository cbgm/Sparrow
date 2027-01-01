package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.data.engine.RelaySelector

/**
 * Before the first connection (onboarding) no node directory is cached, so no relay is known: the signed node
 * directory is fetched then, the same way the connection would fetch it.
 */
internal class NodeDirectoryRelayDataSource(
    private val relaySelector: RelaySelector,
    private val nodeEndpoints: NodeEndpointRemoteDataSource
) : RelayDirectoryDataSource {
    override suspend fun ensureRelays() {
        if (relaySelector.route().isNotEmpty()) return
        nodeEndpoints.resolve(localRoutingId = ORDERING_ROUTING_ID).getOrThrow()
    }

    private companion object {
        // Only orders the gateways of the directory; no route or mailbox uses it.
        const val ORDERING_ROUTING_ID = "scrouting1_onboarding"
    }
}
