package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

class SetAppLockWipeAfterFailedAttemptsUseCase(
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(attempts: Int?): Result<Unit> = repository.setWipeAfterFailedAttempts(attempts)
}
