package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.membership.domain.usecase.RestoreGroupKeysUseCase

/**
 * Puts back the chats, groups, group keys, settings and files of a full backup once its identity was stored, then starts
 * the app again so the restored database is opened. [onProgress] gets 0–100.
 */
class RestoreBackupDataUseCase(
    private val repository: BackupRepository,
    private val restoreGroupKeys: RestoreGroupKeysUseCase
) {
    suspend operator fun invoke(document: String, password: CharArray, onProgress: (Int) -> Unit): Result<Unit> =
        repository.restoreData(document, password, onProgress).flatMap { groupKeys ->
            try {
                restoreGroupKeys(groupKeys)
            } finally {
                groupKeys.forEach { key -> key.key.fill(0) }
            }
        }.onSuccess {
            repository.restartApp()
        }
}
