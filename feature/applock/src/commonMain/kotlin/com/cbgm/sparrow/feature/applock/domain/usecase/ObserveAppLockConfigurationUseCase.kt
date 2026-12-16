package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.model.AppLockConfiguration
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository
import kotlinx.coroutines.flow.Flow

class ObserveAppLockConfigurationUseCase(
    private val repository: AppLockRepository
) {
    operator fun invoke(): Flow<AppLockConfiguration> = repository.observeConfiguration()
}
