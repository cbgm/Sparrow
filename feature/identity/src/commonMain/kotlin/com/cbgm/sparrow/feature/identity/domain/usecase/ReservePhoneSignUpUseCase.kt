package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.PhoneVerificationRepository
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneVerificationSlotStatus
import com.cbgm.sparrow.feature.messaging.domain.usecase.ReservePhoneVerificationSlotUseCase

/**
 * Today's sign-up slot at the phone verifier, asked before any SMS is sent. Firebase test numbers get no SMS and do not
 * count, so in test mode no slot is reserved.
 */
class ReservePhoneSignUpUseCase(
    private val phoneVerificationRepository: PhoneVerificationRepository,
    private val reservePhoneVerificationSlot: ReservePhoneVerificationSlotUseCase
) {
    suspend operator fun invoke(): Result<PhoneVerificationSlotStatus> =
        if (phoneVerificationRepository.isTestMode) {
            Result.success(PhoneVerificationSlotStatus.Reserved(resends = TEST_MODE_RESENDS))
        } else {
            reservePhoneVerificationSlot()
        }

    private companion object {
        const val TEST_MODE_RESENDS = 3
    }
}
