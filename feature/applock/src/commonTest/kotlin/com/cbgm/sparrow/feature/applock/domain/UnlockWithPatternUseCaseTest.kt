package com.cbgm.sparrow.feature.applock.domain

import com.cbgm.sparrow.feature.applock.domain.model.AppLockSession
import com.cbgm.sparrow.feature.applock.domain.model.AppLockUnlockResult
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.usecase.UnlockAppUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.UnlockWithPatternUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnlockWithPatternUseCaseTest {
    private val unlockPattern = listOf(0, 1, 2, 5)
    private val wipePattern = listOf(6, 3, 4, 7)
    private val wrongPattern = listOf(0, 3, 6, 7)

    private fun repository(limit: Int?) =
        FakeAppLockRepository(limit = limit) { pattern ->
            when (pattern) {
                unlockPattern -> AppLockPatternMatch.UNLOCK
                wipePattern -> AppLockPatternMatch.WIPE
                else -> AppLockPatternMatch.NO_MATCH
            }
        }

    @Test
    fun attemptIsCountedBeforeThePatternIsChecked() =
        runTest {
            val repository = repository(limit = 3)

            UnlockWithPatternUseCase(repository, UnlockAppUseCase(AppLockSession()))(wrongPattern).getOrThrow()

            assertEquals(listOf("record", "verify"), repository.calls)
        }

    @Test
    fun reachingTheLimitAsksForTheWipe() =
        runTest {
            val repository = repository(limit = 3)
            val useCase = UnlockWithPatternUseCase(repository, UnlockAppUseCase(AppLockSession()))

            assertEquals(AppLockUnlockResult.NO_MATCH, useCase(wrongPattern).getOrThrow())
            assertEquals(AppLockUnlockResult.NO_MATCH, useCase(wrongPattern).getOrThrow())
            assertEquals(AppLockUnlockResult.LIMIT_REACHED, useCase(wrongPattern).getOrThrow())
        }

    @Test
    fun unlockPatternUnlocksAndResetsTheCountEvenAtTheLimit() =
        runTest {
            val repository = repository(limit = 3)
            val session = AppLockSession()
            val useCase = UnlockWithPatternUseCase(repository, UnlockAppUseCase(session))
            useCase(wrongPattern).getOrThrow()
            useCase(wrongPattern).getOrThrow()

            assertEquals(AppLockUnlockResult.UNLOCKED, useCase(unlockPattern).getOrThrow())
            assertTrue(session.unlocked.value)
            assertEquals(0, repository.attempts)
            assertEquals(listOf("record", "verify", "unlockProtectedData", "reset"), repository.calls.takeLast(4))
        }

    @Test
    fun wipePatternAsksForTheWipeAndDoesNotUnlock() =
        runTest {
            val session = AppLockSession()

            val result = UnlockWithPatternUseCase(repository(limit = null), UnlockAppUseCase(session))(wipePattern).getOrThrow()

            assertEquals(AppLockUnlockResult.WIPE, result)
            assertFalse(session.unlocked.value)
        }

    @Test
    fun withoutALimitWrongPatternsNeverWipe() =
        runTest {
            val useCase = UnlockWithPatternUseCase(repository(limit = null), UnlockAppUseCase(AppLockSession()))

            repeat(20) { assertEquals(AppLockUnlockResult.NO_MATCH, useCase(wrongPattern).getOrThrow()) }
        }
}
