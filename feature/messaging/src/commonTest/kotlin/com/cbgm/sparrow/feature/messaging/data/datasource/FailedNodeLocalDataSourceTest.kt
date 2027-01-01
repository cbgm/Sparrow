package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.domain.model.NodeEndpoint
import kotlin.test.Test
import kotlin.test.assertEquals

class FailedNodeLocalDataSourceTest {
    @Test
    fun failedNodeIsSkippedUntilItsCooldownExpires() {
        var now = 1_000L
        val tracker = FailedNodeLocalDataSource(cooldownMilliseconds = 30_000L, now = { now })
        val nodeA = NodeEndpoint("node-a", "wss://a.example/v1/gateway")
        val nodeB = NodeEndpoint("node-b", "wss://b.example/v1/gateway")

        tracker.recordFailure(nodeA.nodeId)

        assertEquals(listOf(nodeB), tracker.available(listOf(nodeA, nodeB)))
        assertEquals(setOf(nodeA.nodeId), tracker.unavailableNodeIds(listOf(nodeA, nodeB)))
        assertEquals(
            mapOf(nodeA.nodeId to 31_000L),
            tracker.cooldownUntilEpochMillisecondsByNodeId(listOf(nodeA, nodeB))
        )

        now += 30_000L

        assertEquals(listOf(nodeA, nodeB), tracker.available(listOf(nodeA, nodeB)))
        assertEquals(emptySet(), tracker.unavailableNodeIds(listOf(nodeA, nodeB)))
        assertEquals(
            emptyMap(),
            tracker.cooldownUntilEpochMillisecondsByNodeId(listOf(nodeA, nodeB))
        )
    }

    @Test
    fun oldestFailureIsUsedAsProbeWhenEveryNodeIsCoolingDown() {
        var now = 1_000L
        val tracker = FailedNodeLocalDataSource(cooldownMilliseconds = 30_000L, now = { now })
        val nodeA = NodeEndpoint("node-a", "wss://a.example/v1/gateway")
        val nodeB = NodeEndpoint("node-b", "wss://b.example/v1/gateway")

        tracker.recordFailure(nodeA.nodeId)
        now += 1_000L
        tracker.recordFailure(nodeB.nodeId)

        assertEquals(emptyList(), tracker.available(listOf(nodeA, nodeB)))
        assertEquals(nodeA, tracker.probeCandidate(listOf(nodeA, nodeB)))
    }

    @Test
    fun successfulConnectionRemovesPreviousFailure() {
        val tracker = FailedNodeLocalDataSource(cooldownMilliseconds = 30_000L, now = { 1_000L })
        val node = NodeEndpoint("node-a", "wss://a.example/v1/gateway")

        tracker.recordFailure(node.nodeId)
        tracker.recordSuccess(node.nodeId)

        assertEquals(listOf(node), tracker.available(listOf(node)))
        assertEquals(emptySet(), tracker.unavailableNodeIds(listOf(node)))
        assertEquals(
            emptyMap(),
            tracker.cooldownUntilEpochMillisecondsByNodeId(listOf(node))
        )
    }
}
