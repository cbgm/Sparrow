package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneConfigurationRepository

/** Removes a Control Plane the user entered. */
class RemoveManualControlPlaneUseCase(
    private val configuration: ControlPlaneConfigurationRepository
) {
    suspend operator fun invoke(baseUrl: String): Result<Unit> = configuration.removeManual(baseUrl)
}
