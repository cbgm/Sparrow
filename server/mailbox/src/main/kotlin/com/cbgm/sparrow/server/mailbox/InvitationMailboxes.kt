package com.cbgm.sparrow.server.mailbox

/**
 * The limits of an invitation mailbox ([com.cbgm.sparrow.server.protocol.CreateMailboxRequest.invitation]). Its send
 * capability is public, so every deposit is paid with a proof of work and the mailbox holds only a few envelopes. An
 * envelope may be as large as in any mailbox: an invitation carries the sender's profile or group picture (512 px).
 */
internal object InvitationMailboxes {
    const val MAXIMUM_ENVELOPES = 50
    const val MAXIMUM_ENVELOPE_BYTES = 1_024L * 1_024L

    /** Why a deposit is refused, or null when it may be stored. */
    fun rejection(
        storedEnvelopes: Int,
        payloadBytes: Long,
        depositPaid: Boolean
    ): String? =
        when {
            !depositPaid -> "DEPOSIT_WORK_REQUIRED"
            payloadBytes > MAXIMUM_ENVELOPE_BYTES -> "ENVELOPE_TOO_LARGE"
            storedEnvelopes >= MAXIMUM_ENVELOPES -> "MAILBOX_QUOTA_EXCEEDED"
            else -> null
        }
}
