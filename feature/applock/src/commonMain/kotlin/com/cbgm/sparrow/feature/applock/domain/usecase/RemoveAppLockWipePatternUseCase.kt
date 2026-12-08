package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

class RemoveAppLockWipePatternUseCase(
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.removeWipePattern()
}
