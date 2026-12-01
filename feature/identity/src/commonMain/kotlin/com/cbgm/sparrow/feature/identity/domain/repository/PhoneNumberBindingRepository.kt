package com.cbgm.sparrow.feature.identity.domain.repository

import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberBindingStatus
import kotlinx.coroutines.flow.Flow

interface PhoneNumberBindingRepository {
    fun observe(): Flow<PhoneNumberBindingStatus>

    /** Claims the number at the Control Planes now, for example right after a verification. */
    fun requestClaim()
}
