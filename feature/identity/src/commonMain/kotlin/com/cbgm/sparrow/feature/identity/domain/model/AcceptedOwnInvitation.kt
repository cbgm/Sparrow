package com.cbgm.sparrow.feature.identity.domain.model

/**
 * The contact's signed acceptance of OUR invitation, made with keys other than the stored ones (the contact installed
 * Sparrow anew). Kept with the identity review; after the user approved the new keys it completes that same
 * invitation, so the contact never gets a second one.
 */
class AcceptedOwnInvitation(
    inviteChallenge: ByteArray,
    responseChallenge: ByteArray,
    val acceptedAtEpochMilliseconds: Long,
    val autoSharesIdentity: Boolean
) {
    val inviteChallenge = inviteChallenge.copyOf()
    val responseChallenge = responseChallenge.copyOf()

    override fun equals(other: Any?): Boolean =
        other is AcceptedOwnInvitation &&
            inviteChallenge.contentEquals(other.inviteChallenge) &&
            responseChallenge.contentEquals(other.responseChallenge) &&
            acceptedAtEpochMilliseconds == other.acceptedAtEpochMilliseconds &&
            autoSharesIdentity == other.autoSharesIdentity

    override fun hashCode(): Int {
        var result = inviteChallenge.contentHashCode()
        result = 31 * result + responseChallenge.contentHashCode()
        result = 31 * result + acceptedAtEpochMilliseconds.hashCode()
        result = 31 * result + autoSharesIdentity.hashCode()
        return result
    }
}
