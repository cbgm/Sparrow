package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository
import kotlinx.coroutines.flow.Flow

/** When the last backup was made on this device, or null when there is none; shown on the identity overview. */
class ObserveLastBackupAtUseCase(
    private val repository: IdentityRepository
) {
    operator fun invoke(): Flow<Long?> = repository.observeLastBackupAt()
}
