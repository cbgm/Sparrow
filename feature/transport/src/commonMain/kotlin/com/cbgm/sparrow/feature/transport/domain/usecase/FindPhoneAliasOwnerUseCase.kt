package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.repository.PhoneAliasOwnerRepository

class FindPhoneAliasOwnerUseCase(
    private val repository: PhoneAliasOwnerRepository
) {
    suspend operator fun invoke(aliasRoutingId: String): Result<String?> = repository.findOwner(aliasRoutingId)
}
