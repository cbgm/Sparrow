package com.cbgm.sparrow.feature.messaging.domain.model

data class ControlPlaneConfigurationSummary(
    val endpointCount: Int,
    val hasSignedDirectory: Boolean
)
