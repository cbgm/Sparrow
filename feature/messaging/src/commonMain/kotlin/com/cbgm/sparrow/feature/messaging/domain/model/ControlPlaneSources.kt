package com.cbgm.sparrow.feature.messaging.domain.model

data class ControlPlaneSources(
    val statuses: List<ControlPlaneEndpointStatus>,
    val manualBaseUrls: Set<String>,
    val directoryBaseUrls: Set<String>,
    val vouchedBaseUrls: Set<String>,
    val directoryUrl: String?,
    val jsonDirectoryUrl: String?,
    val jsonDirectoryBaseUrls: Set<String>
) {
    companion object {
        val EMPTY =
            ControlPlaneSources(
                statuses = emptyList(),
                manualBaseUrls = emptySet(),
                directoryBaseUrls = emptySet(),
                vouchedBaseUrls = emptySet(),
                directoryUrl = null,
                jsonDirectoryUrl = null,
                jsonDirectoryBaseUrls = emptySet()
            )
    }
}
