package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.feature.backup.domain.model.LastBackup
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import kotlinx.coroutines.flow.Flow

class ObserveLastBackupUseCase(
    private val repository: BackupRepository
) {
    operator fun invoke(): Flow<LastBackup?> = repository.observeLastBackup()
}
