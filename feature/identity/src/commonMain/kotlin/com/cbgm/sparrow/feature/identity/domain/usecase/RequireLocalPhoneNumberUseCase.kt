package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository

/** The device's own phone number, normalized; fails while none is configured. */
class RequireLocalPhoneNumberUseCase(
    private val repository: LocalIdentityProfileRepository
) {
    suspend operator fun invoke(): Result<String> = repository.requirePhoneNumber()
}
