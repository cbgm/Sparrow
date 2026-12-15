package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.model.ControlPlaneConfigurationSummary
import com.cbgm.sparrow.feature.transport.domain.repository.ControlPlaneConfigurationRepository

class GetControlPlaneConfigurationSummaryUseCase(
    private val repository: ControlPlaneConfigurationRepository
) {
    operator fun invoke(): ControlPlaneConfigurationSummary =
        ControlPlaneConfigurationSummary(
            endpointCount = repository.endpoints.value.size,
            hasSignedDirectory = repository.directoryUrl.value != null
        )
}
