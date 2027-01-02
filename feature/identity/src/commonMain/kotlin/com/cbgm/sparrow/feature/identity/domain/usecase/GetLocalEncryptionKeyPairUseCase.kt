package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository

class GetLocalEncryptionKeyPairUseCase(
    private val repository: LocalIdentityKeyRepository
) {
    suspend operator fun invoke(): Result<LocalEncryptionKeyPair> = repository.getEncryptionKeyPair()
}
