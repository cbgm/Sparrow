package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.data.dto.NodeCapabilityDto
import com.cbgm.sparrow.feature.messaging.data.dto.SignedNodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint

internal class NodeEndpointSelectionDataSource(
    private val transportConfigDto: TransportConfigDto
) {
    /**
     * Orders the gateways in an order of their own for each device, so devices spread over them. The
     * [preferredNodeId] goes first while it is listed; the others stay behind it so a failed favourite
     * fails over to them as usual.
     */
    fun select(
        signedDirectory: SignedNodeDirectoryDto,
        localRoutingId: String,
        preferredNodeId: String? = null
    ): List<NodeEndpoint> {
        require(localRoutingId.isNotBlank()) {
            "Local routing ID must not be blank"
        }

        val endpoints =
            signedDirectory.directory.nodes
                .filter { descriptor ->
                    transportConfigDto.supportedProtocolVersion in descriptor.protocolVersions &&
                        NodeCapabilityDto.GATEWAY in descriptor.capabilities
                }.map { descriptor ->
                    NodeEndpoint(
                        nodeId = descriptor.nodeId,
                        websocketUrl = descriptor.clientEndpoint,
                        mailboxRouteEndpoint = descriptor.mailboxEndpoint,
                        mailboxAccessEndpoint =
                            descriptor.mailboxEndpoint.clientAccessibleFrom(descriptor.clientEndpoint)
                    )
                }.distinctBy(NodeEndpoint::nodeId)
                .sortedByDescending { endpoint ->
                    stableSelectionScore(
                        localRoutingId = localRoutingId,
                        nodeId = endpoint.nodeId
                    )
                }

        check(endpoints.isNotEmpty()) {
            "Node directory does not contain a compatible gateway"
        }

        return endpoints.sortedByDescending { endpoint -> endpoint.nodeId == preferredNodeId }
    }

    private fun stableSelectionScore(
        localRoutingId: String,
        nodeId: String
    ): ULong {
        var hash = FNV_OFFSET_BASIS
        "$localRoutingId:$nodeId".forEach { character ->
            hash = hash xor character.code.toULong()
            hash *= FNV_PRIME
        }
        return hash
    }

    private companion object {
        const val FNV_OFFSET_BASIS: ULong = 14_695_981_039_346_656_037uL
        const val FNV_PRIME: ULong = 1_099_511_628_211uL
    }
}

private fun String.clientAccessibleFrom(clientEndpoint: String): String {
    val internalHost = substringAfter("://").substringBefore('/').substringBefore(':')
    if (internalHost !in setOf("localhost", "mailbox", "mailbox-b")) return this

    val clientAuthority = clientEndpoint.substringAfter("://").substringBefore('/')
    val clientHost = clientAuthority.substringBefore(':')
    val gatewayPort = clientAuthority.substringAfter(':', "8094").toIntOrNull() ?: 8094
    val mailboxPort = gatewayPort - if (gatewayPort >= 8_200) 102 else 2
    return "http://$clientHost:$mailboxPort"
}
