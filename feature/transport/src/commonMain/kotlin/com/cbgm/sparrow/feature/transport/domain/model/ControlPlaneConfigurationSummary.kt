package com.cbgm.sparrow.feature.transport.domain.model

data class ControlPlaneConfigurationSummary(
    val endpointCount: Int,
    val hasSignedDirectory: Boolean
)
