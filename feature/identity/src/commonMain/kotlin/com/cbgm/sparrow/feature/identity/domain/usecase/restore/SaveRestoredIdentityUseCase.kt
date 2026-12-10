package com.cbgm.sparrow.feature.identity.domain.usecase.restore

import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.model.IdentityKeyMaterial
import com.cbgm.sparrow.feature.identity.domain.model.PublicIdentity
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.SaveLocalPhoneNameUseCase

/** Stores an identity restored from a backup, checked by [CheckRestorableIdentityUseCase], after the phone number was verified. */
class SaveRestoredIdentityUseCase(
    private val identityRepository: IdentityRepository,
    private val saveLocalPhoneName: SaveLocalPhoneNameUseCase
) {
    suspend operator fun invoke(
        keys: IdentityKeyMaterial,
        phoneNumber: String,
        name: String
    ): Result<PublicIdentity> = safeSuspendCall(logFailure = false) {
        try {
            saveLocalPhoneName(phoneNumber, name).flatMap {
                identityRepository.restoreIdentity(
                    keys.publicIdentity,
                    keys.encryptionPrivateKey,
                    keys.signingPrivateKey
                )
            }
        } finally {
            keys.wipe()
        }
    }.flatMap { it }
}
