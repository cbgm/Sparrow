package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.model.AppLockSession
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

/** Keeps the lock state and timeout in [AppLockSession] current while it runs, so background and return need no read. */
class KeepAppLockSettingsCurrentUseCase(
    private val repository: AppLockRepository,
    private val session: AppLockSession
) {
    suspend operator fun invoke() {
        repository.observeConfiguration().collect { settings -> session.updateSettings(settings.enabled, settings.timeout) }
    }
}
