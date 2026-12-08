package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

class SaveAppLockWipePatternUseCase(
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(pattern: List<Int>): Result<Unit> = repository.saveWipePattern(pattern)
}
