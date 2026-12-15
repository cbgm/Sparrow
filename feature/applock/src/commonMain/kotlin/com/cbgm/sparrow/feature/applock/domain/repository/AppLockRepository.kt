package com.cbgm.sparrow.feature.applock.domain.repository

import com.cbgm.sparrow.core.util.result.ExpectedFailure
import com.cbgm.sparrow.feature.applock.domain.model.AppLockConfiguration
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import kotlinx.coroutines.flow.Flow

interface AppLockRepository {
    fun observeEnabled(): Flow<Boolean>

    fun observeSettingsIntegrity(): Flow<Unit>

    fun observeConfiguration(): Flow<AppLockConfiguration>

    suspend fun setTimeout(timeout: AppLockTimeout): Result<Unit>

    suspend fun setWipeAfterFailedAttempts(attempts: Int?): Result<Unit>

    /**
     * Counts an unlock attempt before its pattern is checked, so ending the app during the check does not skip it.
     * True when the count has reached the failed-attempt limit; false without a limit.
     */
    suspend fun recordAttempt(): Result<Boolean>

    suspend fun resetFailedAttempts(): Result<Unit>

    /**
     * True once when the lock of an older version (device unlock, now removed) was on and no pattern is set yet;
     * the old setting is removed with it.
     */
    suspend fun takeReplacedDeviceLockNotice(): Result<Boolean>

    suspend fun saveUnlockPattern(pattern: List<Int>): Result<Unit>

    suspend fun saveWipePattern(pattern: List<Int>): Result<Unit>

    suspend fun removeUnlockPattern(): Result<Unit>

    suspend fun removeWipePattern(): Result<Unit>

    /** Checks the unlock and the wipe pattern; both are always computed, so the time taken does not tell whether a wipe pattern exists. */
    suspend fun verifyPattern(pattern: List<Int>): Result<AppLockPatternMatch>

    /**
     * After the unlock pattern matched: opens the database key bound to [pattern], or binds it when the lock is on
     * and the key is not bound yet (after an update, or when an earlier change was interrupted).
     */
    suspend fun unlockProtectedData(pattern: List<Int>): Result<Unit>
}

class AppLockSettingsTamperedException(
    cause: Throwable? = null
) : IllegalStateException("App Lock settings integrity validation failed", cause)

enum class AppLockPatternMatch {
    UNLOCK,
    WIPE,
    NO_MATCH
}

class WipePatternMustDifferException :
    IllegalArgumentException(
        "The wipe pattern must be different from the unlock pattern"
    ),
    ExpectedFailure
