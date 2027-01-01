package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.data.dto.NodeCapabilityDto
import com.cbgm.sparrow.feature.messaging.data.dto.NodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.SignedNodeDirectoryDto
import com.cbgm.sparrow.feature.messaging.data.dto.SparrowNodeDescriptorDto
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.domain.model.GatewayNode
import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint
import com.cbgm.sparrow.feature.messaging.domain.model.toGatewayNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PreferredNodeSelectionTest {
    private val selector = NodeEndpointSelectionDataSource(TransportConfigDto())
    private val directory =
        SignedNodeDirectoryDto(
            directory =
                NodeDirectoryDto(
                    generatedAtEpochMilliseconds = 0L,
                    validUntilEpochMilliseconds = 1L,
                    nodes =
                        listOf(
                            descriptor("node-a"),
                            descriptor("node-b"),
                            descriptor("node-c")
                        )
                ),
            authorityNodeId = "authority",
            authorityPublicKey = byteArrayOf(),
            signature = byteArrayOf()
        )

    @Test
    fun withoutAFavouriteEveryNodeIsListedInTheSameOrderEachTime() {
        val automatic = select(preferredNodeId = null)

        assertEquals(setOf("node-a", "node-b", "node-c"), automatic.toSet())
        assertEquals(automatic, select(preferredNodeId = null))
    }

    @Test
    fun favouriteComesFirstAndTheOthersStayAsFailover() {
        val automatic = select(preferredNodeId = null)

        assertEquals(listOf("node-b") + (automatic - "node-b"), select(preferredNodeId = "node-b"))
    }

    @Test
    fun aFavouriteMissingFromTheDirectoryChangesNothing() {
        assertEquals(select(preferredNodeId = null), select(preferredNodeId = "gone"))
    }

    @Test
    fun searchMatchesAddressNodeIdAndDottedIp() {
        val node = GatewayNode("abcdef123456", "gateway-80-131-151-133.sslip.io")

        assertTrue(node.matches(""))
        assertTrue(node.matches("SSLIP"))
        assertTrue(node.matches("80.131.151.133"))
        assertTrue(node.matches("abcdef"))
        assertFalse(node.matches("example.org"))
    }

    @Test
    fun addressIsTheHostOfTheGatewayUrl() {
        val node = NodeEndpoint(nodeId = "n", websocketUrl = "wss://node.example.org:8443/v1/gateway").toGatewayNode()

        assertEquals("node.example.org:8443", node.address)
    }

    private fun select(preferredNodeId: String?): List<String> =
        selector.select(directory, localRoutingId = "me", preferredNodeId = preferredNodeId).map(NodeEndpoint::nodeId)

    private fun descriptor(nodeId: String) =
        SparrowNodeDescriptorDto(
            nodeId = nodeId,
            clientEndpoint = "wss://$nodeId.example.org/v1/gateway",
            mailboxEndpoint = "https://$nodeId.example.org/mailbox",
            identityPublicKey = byteArrayOf(),
            protocolVersions = setOf(TransportConfigDto().supportedProtocolVersion),
            capabilities = setOf(NodeCapabilityDto.GATEWAY),
            validUntilEpochMilliseconds = 1L,
            signature = byteArrayOf()
        )
}
