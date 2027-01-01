package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model

import com.cbgm.sparrow.core.util.result.safeCall
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Poll votes name voters by local contact IDs, which mean nothing on another device. A pinned poll travels to members
 * who never received its message, so its voters travel as group signing keys and each receiver maps them back
 * to its own contacts. A voter the receiver does not know keeps the key form: the vote still counts, without a name.
 */
@OptIn(ExperimentalEncodingApi::class)
object PinnedPollVoterPolicy {
    private const val PREFIX = "member:"

    fun voterOf(signingPublicKey: ByteArray): String = PREFIX + Base64.encode(signingPublicKey)

    /** The signing key a shared voter ID names, or null for a local voter ID. */
    fun signingKeyOf(voterId: String): ByteArray? =
        voterId.takeIf { id -> id.startsWith(PREFIX) }
            ?.removePrefix(PREFIX)
            ?.let { encoded -> safeCall(logFailure = false) { Base64.decode(encoded) }.getOrNull() }
            ?.takeIf(ByteArray::isNotEmpty)
}
