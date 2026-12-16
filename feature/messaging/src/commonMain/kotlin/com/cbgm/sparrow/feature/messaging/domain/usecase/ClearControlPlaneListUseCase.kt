package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneConfigurationRepository

/** Removes the legacy JSON list as a source; the addresses it gave stay until replaced. */
class ClearControlPlaneListUseCase(
    private val configuration: ControlPlaneConfigurationRepository
) {
    suspend operator fun invoke(): Result<Unit> = configuration.clearJsonDirectory()
}
