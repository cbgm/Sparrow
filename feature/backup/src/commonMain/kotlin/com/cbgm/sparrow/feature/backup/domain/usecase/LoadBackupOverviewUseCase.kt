package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.feature.backup.domain.model.BackupOverview
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository

class LoadBackupOverviewUseCase(
    private val repository: BackupRepository
) {
    suspend operator fun invoke(): Result<BackupOverview> = repository.loadOverview()
}
