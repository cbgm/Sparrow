package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneNumberBindingRepository

/** Claims [phoneNumber] at the Control Planes now, for example right after a verification. */
class ClaimPhoneNumberUseCase(
    private val repository: PhoneNumberBindingRepository
) {
    suspend operator fun invoke(phoneNumber: String) = repository.requestClaim(phoneNumber)
}
