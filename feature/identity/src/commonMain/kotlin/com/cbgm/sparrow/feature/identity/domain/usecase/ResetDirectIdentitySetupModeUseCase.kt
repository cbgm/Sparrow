package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.DirectIdentitySetupModeRepository

/** Puts the identity setup mode back to its default, for example when local data is cleared. */
class ResetDirectIdentitySetupModeUseCase(
    private val repository: DirectIdentitySetupModeRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.resetMode()
}
