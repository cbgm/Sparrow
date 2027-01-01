package com.cbgm.sparrow.feature.messaging.data.mapper

import com.cbgm.sparrow.feature.messaging.data.dto.RelayPayloadDto
import com.cbgm.sparrow.feature.messaging.data.dto.writeShort

/** [data] cut into stream parts of at most [RelayPayloadDto.MAXIMUM_DATA_BYTES]; at least one, possibly empty. */
internal fun streamParts(data: ByteArray): List<ByteArray> =
    (data.indices step RelayPayloadDto.MAXIMUM_DATA_BYTES)
        .map { start -> data.copyOfRange(start, minOf(start + RelayPayloadDto.MAXIMUM_DATA_BYTES, data.size)) }
        .ifEmpty { listOf(ByteArray(0)) }

/** EXTEND data: `url length (2) || url (UTF-8) || the app's ephemeral key for the next hop (32)`. */
internal fun extendRequest(
    url: String,
    ephemeralPublicKey: ByteArray
): ByteArray {
    val urlBytes = url.encodeToByteArray()
    return ByteArray(2 + urlBytes.size + ephemeralPublicKey.size).also { bytes ->
        writeShort(bytes, 0, urlBytes.size)
        urlBytes.copyInto(bytes, destinationOffset = 2)
        ephemeralPublicKey.copyInto(bytes, destinationOffset = 2 + urlBytes.size)
    }
}
