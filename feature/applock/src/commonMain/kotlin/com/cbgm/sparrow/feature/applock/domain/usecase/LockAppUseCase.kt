package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.model.AppLockSession

/**
 * Locks this process at once. Sparrow's connection service keeps the process alive when the app is swiped away, so
 * closing the app's screen must lock like a new start does.
 */
class LockAppUseCase(
    private val session: AppLockSession
) {
    operator fun invoke() = session.lock()
}
