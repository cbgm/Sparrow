package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.PhoneVerificationSlotStatus
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAttestationRepository

/** Asks the phone verifier for today's sign-up slot before any SMS is sent. */
class ReservePhoneVerificationSlotUseCase(
    private val repository: PhoneAttestationRepository
) {
    suspend operator fun invoke(): Result<PhoneVerificationSlotStatus> = repository.reserveSlot()
}
