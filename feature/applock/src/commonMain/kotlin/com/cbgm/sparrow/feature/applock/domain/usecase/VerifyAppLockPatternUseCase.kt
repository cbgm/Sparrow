package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

class VerifyAppLockPatternUseCase(
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(pattern: List<Int>): Result<AppLockPatternMatch> = repository.verifyPattern(pattern)
}
