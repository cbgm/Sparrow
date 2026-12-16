package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.PhoneNumberBindingStatus
import kotlinx.coroutines.flow.Flow

/**
 * Whether the Control Planes of the current network bound the device's phone number. A number proves itself once per
 * network: after a switch to another network it has to be verified again.
 */
interface PhoneNumberBindingRepository {
    fun observe(): Flow<PhoneNumberBindingStatus>

    /** Claims the number at the Control Planes now instead of at the next scheduled claim (after a verification). */
    fun requestClaim()
}
