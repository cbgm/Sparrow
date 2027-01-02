package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.applock.domain.model.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.model.AppLockUnlockResult
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

/**
 * A pattern drawn on the lock screen. The attempt is counted before the pattern is checked and the count is reset
 * after the unlock pattern, so ending the app while the pattern is checked cannot avoid the failed-attempt limit.
 * The unlock pattern also opens the database key bound to it, before the app is shown.
 */
class UnlockWithPatternUseCase(
    private val repository: AppLockRepository,
    private val unlockApp: UnlockAppUseCase
) {
    suspend operator fun invoke(pattern: List<Int>): Result<AppLockUnlockResult> =
        safeSuspendCall(logFailure = false) {
            val limitReached = repository.recordAttempt().getOrThrow()
            when (repository.verifyPattern(pattern).getOrThrow()) {
                AppLockPatternMatch.UNLOCK -> {
                    repository.unlockProtectedData(pattern).getOrThrow()
                    repository.resetFailedAttempts().getOrThrow()
                    unlockApp()
                    AppLockUnlockResult.UNLOCKED
                }

                AppLockPatternMatch.WIPE -> AppLockUnlockResult.WIPE
                AppLockPatternMatch.NO_MATCH -> if (limitReached) AppLockUnlockResult.LIMIT_REACHED else AppLockUnlockResult.NO_MATCH
            }
        }
}
