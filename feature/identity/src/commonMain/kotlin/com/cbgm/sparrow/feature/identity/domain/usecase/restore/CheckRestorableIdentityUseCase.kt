package com.cbgm.sparrow.feature.identity.domain.usecase.restore

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.identity.domain.model.IdentityKeyMaterial
import com.cbgm.sparrow.feature.identity.domain.model.IdentityStatus
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository

/**
 * Checks in memory, before anything is stored, that [keys] from a backup can become this device's identity: there is no
 * identity yet, and the key pairs belong together.
 */
class CheckRestorableIdentityUseCase(
    private val identityRepository: IdentityRepository
) {
    suspend operator fun invoke(keys: IdentityKeyMaterial): Result<Unit> =
        identityRepository.getStatus().flatMap { status ->
            safeCall(logFailure = false) {
                check(status == IdentityStatus.NOT_CREATED) {
                    "An identity already exists. Import cannot overwrite existing keys."
                }
            }
        }.flatMap {
            identityRepository.validateIdentityKeys(keys.publicIdentity, keys.encryptionPrivateKey, keys.signingPrivateKey)
        }
}
