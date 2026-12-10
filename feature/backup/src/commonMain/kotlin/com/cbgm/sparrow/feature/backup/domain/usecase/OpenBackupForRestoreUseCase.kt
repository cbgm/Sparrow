package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.feature.backup.domain.model.OpenedBackup
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.restore.CheckRestorableIdentityUseCase

/**
 * Opens the backup document picked on the welcome page and checks its identity in memory; nothing is stored. The
 * caller owns the returned private keys and must wipe them.
 */
class OpenBackupForRestoreUseCase(
    private val repository: BackupRepository,
    private val checkRestorableIdentity: CheckRestorableIdentityUseCase
) {
    suspend operator fun invoke(document: String, password: CharArray): Result<OpenedBackup> =
        repository.open(document, password).flatMap { backup ->
            checkRestorableIdentity(backup.keys).map { backup }.onFailure { backup.keys.wipe() }
        }
}
