package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAttestationRepository
import kotlinx.coroutines.flow.Flow

class ObservePhoneVerificationLimitReachedUseCase(
    private val repository: PhoneAttestationRepository
) {
    operator fun invoke(): Flow<Boolean> = repository.observeLimitReached()
}
