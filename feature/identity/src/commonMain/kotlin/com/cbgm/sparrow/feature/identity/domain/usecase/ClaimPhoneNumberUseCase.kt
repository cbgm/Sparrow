package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.PhoneNumberBindingRepository

/** After a verification: claims the number at the current network's Control Planes right away. */
class ClaimPhoneNumberUseCase(
    private val repository: PhoneNumberBindingRepository
) {
    operator fun invoke() = repository.requestClaim()
}
