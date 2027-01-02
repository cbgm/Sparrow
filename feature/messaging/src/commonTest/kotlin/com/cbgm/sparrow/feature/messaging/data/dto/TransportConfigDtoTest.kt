package com.cbgm.sparrow.feature.messaging.data.dto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TransportConfigDtoTest {
    @Test
    fun defaultTransportTimingIsValid() {
        val config =
            TransportConfigDto(
                trustedRegistryRootNodeId = "authority"
            )

        assertEquals(10_000L, config.directoryRefreshIntervalMilliseconds)
        assertEquals(60_000L, config.failedNodeCooldownMilliseconds)
    }

    @Test
    fun blankAuthorityNodeIdIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            TransportConfigDto(
                trustedRegistryRootNodeId = ""
            )
        }
    }
}
