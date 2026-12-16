package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneNumberBindingRepository

/** Claims the phone number at the Control Planes now, for example right after a verification. */
class ClaimPhoneNumberUseCase(
    private val repository: PhoneNumberBindingRepository
) {
    operator fun invoke() = repository.requestClaim()
}
