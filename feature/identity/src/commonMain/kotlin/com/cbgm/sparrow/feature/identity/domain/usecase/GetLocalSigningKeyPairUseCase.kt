package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository

class GetLocalSigningKeyPairUseCase(
    private val repository: LocalIdentityKeyRepository
) {
    suspend operator fun invoke(): Result<LocalSigningKeyPair> = repository.getSigningKeyPair()
}
