package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.DirectIdentitySetupMode
import com.cbgm.sparrow.feature.identity.domain.repository.DirectIdentitySetupModeRepository

/** How new direct contacts get the identity: automatically or only after approval. */
class GetDirectIdentitySetupModeUseCase(
    private val repository: DirectIdentitySetupModeRepository
) {
    suspend operator fun invoke(): Result<DirectIdentitySetupMode> = repository.getMode()
}
