package com.cbgm.sparrow.protocol.phone

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the Control Planes of the current network bound the device's phone number. A number proves itself once per
 * network: after a switch to another network (another Directory and its phone verifier) it has to be verified again.
 */
interface PhoneNumberBindingSource {
    val binding: StateFlow<PhoneNumberBinding>

    /** Claims the number at the Control Planes now instead of at the next scheduled claim (after a verification). */
    fun requestClaim()
}

enum class PhoneNumberBinding {
    /** No Control Plane answered yet. */
    UNKNOWN,

    /** At least one Control Plane bound the number to this device. */
    BOUND,

    /** The Control Planes answered, but none bound the number: it needs a verification on this network. */
    NEEDS_VERIFICATION
}
