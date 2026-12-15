package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.identity.domain.model.PublicIdentity
import com.cbgm.sparrow.feature.identity.domain.usecase.restore.RepairIdentityKeysUseCase

/**
 * Puts back the private keys of the identity on this device from a backup document, keeping chats and contacts. A
 * backup of another identity fails with IdentityMismatchException.
 */
class RepairIdentityFromBackupUseCase(
    private val repository: BackupRepository,
    private val repairIdentityKeys: RepairIdentityKeysUseCase
) {
    suspend operator fun invoke(document: String, password: CharArray): Result<PublicIdentity> =
        repository.readIdentityKeys(document, password).flatMap { keys ->
            try {
                repairIdentityKeys(keys)
            } finally {
                keys.wipe()
            }
        }
}
