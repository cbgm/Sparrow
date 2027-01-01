package com.cbgm.sparrow.feature.messaging.data.dto

/**
 * Envelopes read one by one. Anyone can address an envelope to a user, so one unreadable entry must neither hide
 * the others nor end a session; its ID, when still readable, is kept so it can be acknowledged and dropped instead
 * of being delivered again on every reconnect until it expires.
 */
internal class DecodedEnvelopesDto<T>(
    val envelopes: List<T>,
    val unreadableEnvelopeIds: List<String>
)
