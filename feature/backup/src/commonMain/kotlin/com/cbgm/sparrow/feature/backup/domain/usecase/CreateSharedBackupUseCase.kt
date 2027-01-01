package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.model.backupFileName
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository

/** Creates a backup of [content] in Sparrow's own folder for sharing and returns its address for the share sheet. */
class CreateSharedBackupUseCase(
    private val repository: BackupRepository,
    private val createBackup: CreateBackupUseCase
) {
    suspend operator fun invoke(content: BackupContent, password: CharArray): Result<String> =
        repository.shareDestination(backupFileName(SystemClock.nowEpochMilliseconds())).mapCatching { destination ->
            createBackup(content, password, destination).getOrThrow()
            destination
        }
}
