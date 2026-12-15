package com.cbgm.sparrow.feature.messaging.domain.model

/** Whether the current network's Control Planes bound the phone number to this device. */
enum class PhoneNumberBindingStatus {
    UNKNOWN,
    BOUND,

    /** Not proven on this network (for example after switching networks): verify the number again. */
    NEEDS_VERIFICATION
}
