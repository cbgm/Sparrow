package com.cbgm.sparrow.feature.messaging.data.dto

import com.cbgm.sparrow.feature.messaging.data.mapper.circuitUrl
import com.cbgm.sparrow.feature.messaging.data.mapper.relayUrl

/**
 * One relay of an onion route: [relayUrl] is its `POST /v1/relay`, [circuitUrl] its `/v1/circuit` WebSocket. [operator]
 * is who runs it as declared in its descriptor, normalized; a node that declares none counts as its own operator.
 */
internal class RelayHopDto(
    val nodeId: String,
    val relayUrl: String,
    val circuitUrl: String,
    val relayKey: ByteArray,
    val operator: String = nodeId
)
