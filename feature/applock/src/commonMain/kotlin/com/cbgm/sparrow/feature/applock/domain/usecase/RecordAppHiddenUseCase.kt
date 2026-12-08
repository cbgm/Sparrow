package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.applock.domain.model.AppLockSession

/** Notes when the unlocked app went to the background; runs at once, so leaving quickly cannot skip it. */
class RecordAppHiddenUseCase(
    private val session: AppLockSession,
    private val now: () -> Long = SystemClock::nowEpochMilliseconds
) {
    operator fun invoke() = session.hidden(now())
}
