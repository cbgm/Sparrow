package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.repository.ControlPlaneDirectoryRepository

/** Restores the Control Planes of the verified directory cache; the result is how many it holds. */
class RestoreControlPlaneDirectoryUseCase(
    private val repository: ControlPlaneDirectoryRepository
) {
    suspend operator fun invoke(): Result<Int> = repository.restoreCached()
}
