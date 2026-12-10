package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository

/**
 * Puts back the chats, groups, settings and files of a full backup once its identity was stored, then starts the app
 * again so the restored database is opened. [onProgress] gets 0–100.
 */
class RestoreBackupDataUseCase(
    private val repository: BackupRepository
) {
    suspend operator fun invoke(document: String, password: CharArray, onProgress: (Int) -> Unit): Result<Unit> =
        repository.restoreData(document, password, onProgress).onSuccess {
            repository.restartApp()
        }
}
