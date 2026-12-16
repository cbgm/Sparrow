package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

class GetLocalSigningKeyPairUseCase(
    private val repository: LocalIdentityKeyRepository
) {
    suspend operator fun invoke(): Result<LocalSigningKeyPair> = repository.getSigningKeyPair()
}
