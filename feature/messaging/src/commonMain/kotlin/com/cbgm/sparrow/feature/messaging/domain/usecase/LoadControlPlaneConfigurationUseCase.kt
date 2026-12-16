package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneConfigurationRepository

/** Loads the saved Control Plane configuration and, when none was chosen yet, uses [defaultDirectoryUrl]. */
class LoadControlPlaneConfigurationUseCase(
    private val repository: ControlPlaneConfigurationRepository
) {
    suspend operator fun invoke(defaultDirectoryUrl: String): Result<Unit> {
        repository.initialize()
        return repository.useDefaultDirectoryUrlIfUnconfigured(defaultDirectoryUrl)
    }
}
