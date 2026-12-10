package com.cbgm.sparrow.feature.settings.domain.usecase

import com.cbgm.sparrow.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveLastBackupAtUseCase(
    private val repository: SettingsRepository
) {
    operator fun invoke(): Flow<Long?> = repository.observeLastBackupAt()
}
