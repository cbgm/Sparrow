package com.cbgm.sparrow.feature.identity.domain.usecase.restore

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.feature.identity.domain.model.PublicIdentity
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository

/**
 * Puts back the private keys of the identity on this device from a backup document, keeping chats and contacts. A
 * backup of another identity fails with IdentityMismatchException.
 */
class RepairIdentityFromBackupUseCase(
    private val identityRepository: IdentityRepository
) {
    suspend operator fun invoke(document: String, password: CharArray): Result<PublicIdentity> =
        identityRepository.readBackupKeys(document, password).flatMap { keys ->
            try {
                identityRepository.repairIdentityKeys(keys.publicIdentity, keys.encryptionPrivateKey, keys.signingPrivateKey)
            } finally {
                keys.wipe()
            }
        }
}
