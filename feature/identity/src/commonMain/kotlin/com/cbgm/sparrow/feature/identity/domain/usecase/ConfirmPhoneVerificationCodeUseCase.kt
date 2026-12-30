package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.PhoneVerificationRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.KeepPhoneVerificationTokenUseCase

/** Confirms the SMS code; the token proving the number is kept for the first alias claim. */
class ConfirmPhoneVerificationCodeUseCase(
    private val repository: PhoneVerificationRepository,
    private val keepPhoneVerificationToken: KeepPhoneVerificationTokenUseCase
) {
    suspend operator fun invoke(
        verificationId: String,
        code: String
    ): Result<Unit> {
        val token = repository.confirmCode(verificationId, code).getOrElse { error -> return Result.failure(error) }
        keepPhoneVerificationToken(token)
        return Result.success(Unit)
    }
}
