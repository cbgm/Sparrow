package com.cbgm.sparrow.feature.messaging.data.controlplane

/** The phone verifier's answer to a sign-up slot request. */
internal sealed interface PhoneVerificationSlot {
    /** [slot] goes with the attestation; the SMS code may be sent [resends] more times. */
    data class Reserved(
        val slot: String,
        val expiresAtEpochMilliseconds: Long,
        val resends: Int
    ) : PhoneVerificationSlot {
        override fun toString(): String = "Reserved(slot=redacted, resends=$resends)"
    }

    /** Today's sign-ups are used up; the next day starts at [retryAtEpochMilliseconds]. */
    data class DayFull(
        val retryAtEpochMilliseconds: Long
    ) : PhoneVerificationSlot

    /** The Directory verifies no phone numbers: the SMS is sent without a slot, and the number stays unverified. */
    data object NotOffered : PhoneVerificationSlot
}
