package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneDirectoryRepository

/** Forgets the pinned key of the removed directory; only an explicit removal does this. */
class ForgetControlPlaneDirectoryTrustUseCase(
    private val synchronizer: ControlPlaneDirectoryRepository
) {
    suspend operator fun invoke(): Result<Unit> = synchronizer.forgetDirectoryTrustOnUserRemoval()
}
