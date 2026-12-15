package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository

class GetLocalSigningPublicKeyUseCase(
    private val repository: LocalIdentityKeyRepository
) {
    suspend operator fun invoke(): Result<ByteArray> = repository.getSigningPublicKey()
}
