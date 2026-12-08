package com.cbgm.sparrow.feature.applock.domain

import com.cbgm.sparrow.feature.applock.domain.model.AppLockSession
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.applock.domain.usecase.KeepAppLockSettingsCurrentUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.LockAppUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RecordAppHiddenUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RecordAppVisibleUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLockTimeoutTest {
    @Test
    fun timeoutExpiresAfterItsDuration() {
        assertFalse(AppLockTimeout.FIVE_MINUTES.hasExpired(hiddenAtEpochMilliseconds = 0L, nowEpochMilliseconds = 299_999L))
        assertTrue(AppLockTimeout.FIVE_MINUTES.hasExpired(hiddenAtEpochMilliseconds = 0L, nowEpochMilliseconds = 300_000L))
        assertFalse(AppLockTimeout.ON_RESTART.hasExpired(hiddenAtEpochMilliseconds = 0L, nowEpochMilliseconds = Long.MAX_VALUE))
    }

    @Test
    fun aClockSetBackwardsCountsAsExpired() {
        assertTrue(AppLockTimeout.THIRTY_MINUTES.hasExpired(hiddenAtEpochMilliseconds = 1_000L, nowEpochMilliseconds = 0L))
    }

    @Test
    fun theAppLocksAgainAfterTheTimeoutInTheBackground() =
        runTest {
            val session = AppLockSession().apply { unlock() }
            var now = 0L
            RecordAppHiddenUseCase(session.with(AppLockTimeout.FIVE_MINUTES)) { now }()
            now = 300_000L
            RecordAppVisibleUseCase(session) { now }()

            assertFalse(session.unlocked.value)
        }

    @Test
    fun aShortTripToAnotherAppKeepsItUnlocked() =
        runTest {
            val session = AppLockSession().apply { unlock() }
            var now = 0L
            RecordAppHiddenUseCase(session.with(AppLockTimeout.FIVE_MINUTES)) { now }()
            now = 10_000L
            RecordAppVisibleUseCase(session) { now }()

            assertTrue(session.unlocked.value)
        }

    @Test
    fun goingToTheBackgroundWhileLockedStartsNoTimer() =
        runTest {
            val session = AppLockSession()
            RecordAppHiddenUseCase(session.with(AppLockTimeout.IMMEDIATELY)) { 0L }()
            session.unlock()
            RecordAppVisibleUseCase(session) { 1_000_000L }()

            assertTrue(session.unlocked.value)
        }

    @Test
    fun closingTheAppLocksAtOnceEvenOnlyOnRestart() =
        runTest {
            val session = AppLockSession()
            session.unlock()
            RecordAppHiddenUseCase(session.with(AppLockTimeout.ON_RESTART)) { 0L }()

            LockAppUseCase(session)()
            RecordAppVisibleUseCase(session) { 1L }()

            assertFalse(session.unlocked.value)
        }

    @Test
    fun beforeTheSettingsAreKnownTheStrictestTimeoutApplies() =
        runTest {
            val session = AppLockSession().apply { unlock() }
            RecordAppHiddenUseCase(session) { 0L }()
            RecordAppVisibleUseCase(session) { 3_000L }()

            assertFalse(session.unlocked.value)
        }

    @Test
    fun settingsFollowTheStoredOnes() =
        runTest {
            val session = AppLockSession().apply { unlock() }
            KeepAppLockSettingsCurrentUseCase(FakeAppLockRepository(timeout = AppLockTimeout.FIVE_MINUTES), session)()
            RecordAppHiddenUseCase(session) { 0L }()
            RecordAppVisibleUseCase(session) { 10_000L }()

            assertTrue(session.unlocked.value)
        }

    private fun AppLockSession.with(timeout: AppLockTimeout) = apply { updateSettings(enabled = true, timeout = timeout) }
}
