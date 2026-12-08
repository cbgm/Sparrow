package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository
import kotlinx.coroutines.flow.Flow

/** Fails with [com.cbgm.sparrow.feature.applock.domain.repository.AppLockSettingsTamperedException] when the stored settings were altered or removed. */
class ObserveAppLockIntegrityUseCase(
    private val repository: AppLockRepository
) {
    operator fun invoke(): Flow<Unit> = repository.observeSettingsIntegrity()
}
