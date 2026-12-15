package com.cbgm.sparrow.protocol.mailbox

import kotlinx.serialization.Serializable

@Serializable
data class MailboxDeliveryRoute(
    val routeId: String,
    val nodeId: String,
    val nodeEndpoint: String,
    val mailboxId: String,
    val sendCapability: String,
    val sequence: Long,
    val expiresAtEpochMilliseconds: Long,
    val identitySignature: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MailboxDeliveryRoute) return false

        return routeId == other.routeId &&
            nodeId == other.nodeId &&
            nodeEndpoint == other.nodeEndpoint &&
            mailboxId == other.mailboxId &&
            sendCapability == other.sendCapability &&
            sequence == other.sequence &&
            expiresAtEpochMilliseconds == other.expiresAtEpochMilliseconds &&
            identitySignature.contentEquals(other.identitySignature)
    }

    override fun hashCode(): Int {
        var result = routeId.hashCode()
        result = 31 * result + nodeId.hashCode()
        result = 31 * result + nodeEndpoint.hashCode()
        result = 31 * result + mailboxId.hashCode()
        result = 31 * result + sendCapability.hashCode()
        result = 31 * result + sequence.hashCode()
        result = 31 * result + expiresAtEpochMilliseconds.hashCode()
        result = 31 * result + identitySignature.contentHashCode()
        return result
    }
}

data class LocalMailboxCredential(
    val contactId: String,
    val deliveryRoute: MailboxDeliveryRoute,
    val accessEndpoint: String,
    val retrievalCapability: String,
    val revocationPending: Boolean = false
)
