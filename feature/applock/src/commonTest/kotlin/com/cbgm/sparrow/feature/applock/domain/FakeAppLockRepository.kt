package com.cbgm.sparrow.feature.applock.domain

import com.cbgm.sparrow.feature.applock.domain.model.AppLockConfiguration
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Records the calls of the lock-screen flow in order; settings changes are not used by these tests. */
internal class FakeAppLockRepository(
    private val timeout: AppLockTimeout = AppLockTimeout.DEFAULT,
    private val limit: Int? = null,
    private val match: (List<Int>) -> AppLockPatternMatch = { AppLockPatternMatch.NO_MATCH }
) : AppLockRepository {
    val calls = mutableListOf<String>()
    var attempts = 0

    override fun observeEnabled(): Flow<Boolean> = flowOf(true)

    override fun observeSettingsIntegrity(): Flow<Unit> = flowOf(Unit)

    override fun observeConfiguration(): Flow<AppLockConfiguration> =
        flowOf(AppLockConfiguration(enabled = true, timeout = timeout, wipeAfterFailedAttempts = limit))

    override suspend fun recordAttempt(): Result<Boolean> {
        calls += "record"
        val currentLimit = limit ?: return Result.success(false)
        attempts += 1
        return Result.success(attempts >= currentLimit)
    }

    override suspend fun resetFailedAttempts(): Result<Unit> {
        calls += "reset"
        attempts = 0
        return Result.success(Unit)
    }

    override suspend fun verifyPattern(pattern: List<Int>): Result<AppLockPatternMatch> {
        calls += "verify"
        return Result.success(match(pattern))
    }

    override suspend fun takeReplacedDeviceLockNotice(): Result<Boolean> = Result.success(false)

    override suspend fun unlockProtectedData(pattern: List<Int>): Result<Unit> {
        calls += "unlockProtectedData"
        return Result.success(Unit)
    }

    override suspend fun setTimeout(timeout: AppLockTimeout): Result<Unit> = error("Not used")

    override suspend fun setWipeAfterFailedAttempts(attempts: Int?): Result<Unit> = error("Not used")

    override suspend fun saveUnlockPattern(pattern: List<Int>): Result<Unit> = error("Not used")

    override suspend fun saveWipePattern(pattern: List<Int>): Result<Unit> = error("Not used")

    override suspend fun removeUnlockPattern(): Result<Unit> = error("Not used")

    override suspend fun removeWipePattern(): Result<Unit> = error("Not used")
}
