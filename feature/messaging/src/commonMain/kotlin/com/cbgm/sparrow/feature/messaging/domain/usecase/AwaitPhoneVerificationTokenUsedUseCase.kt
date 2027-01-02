package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAttestationRepository

/** Returns once the verified number's token was used by an alias claim (or dropped); it only ever lives in memory. */
class AwaitPhoneVerificationTokenUsedUseCase(
    private val repository: PhoneAttestationRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.awaitTokenUsed()
}
