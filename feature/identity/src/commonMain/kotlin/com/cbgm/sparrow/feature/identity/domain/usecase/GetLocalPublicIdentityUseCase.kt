package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.LocalPublicIdentity
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository

class GetLocalPublicIdentityUseCase(
    private val repository: LocalIdentityKeyRepository
) {
    suspend operator fun invoke(): Result<LocalPublicIdentity> = repository.getLocalPublicIdentity()
}
