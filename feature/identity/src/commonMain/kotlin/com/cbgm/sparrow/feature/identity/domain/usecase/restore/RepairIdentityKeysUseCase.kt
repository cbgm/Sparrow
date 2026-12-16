package com.cbgm.sparrow.feature.identity.domain.usecase.restore

import com.cbgm.sparrow.feature.identity.domain.model.IdentityKeyMaterial
import com.cbgm.sparrow.feature.identity.domain.model.PublicIdentity
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository

/**
 * Puts the private keys from [keys] back for the identity already on this device, keeping chats and contacts. Keys of
 * another identity fail with IdentityMismatchException. The caller wipes [keys].
 */
class RepairIdentityKeysUseCase(
    private val identityRepository: IdentityRepository
) {
    suspend operator fun invoke(keys: IdentityKeyMaterial): Result<PublicIdentity> =
        identityRepository.repairIdentityKeys(keys.publicIdentity, keys.encryptionPrivateKey, keys.signingPrivateKey)
}
