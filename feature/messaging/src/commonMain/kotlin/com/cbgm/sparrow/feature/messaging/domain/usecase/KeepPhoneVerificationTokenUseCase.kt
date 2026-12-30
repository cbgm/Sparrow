package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAttestationRepository

/** Keeps the token of a verified number for the next alias claim, which proves the number with it once. */
class KeepPhoneVerificationTokenUseCase(
    private val repository: PhoneAttestationRepository
) {
    suspend operator fun invoke(token: String) = repository.keepToken(token)
}
