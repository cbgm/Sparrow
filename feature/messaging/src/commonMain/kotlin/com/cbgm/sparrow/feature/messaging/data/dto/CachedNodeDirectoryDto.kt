package com.cbgm.sparrow.feature.messaging.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CachedNodeDirectoryDto(
    val encodedDirectory: String,
    @SerialName("trustedAuthorityNodeId")
    val trustedRootNodeId: String,
    val sourceControlPlaneBaseUrl: String? = null,
    val trustedRootsByControlPlane: Map<String, String> = emptyMap()
) {
    fun trustedRootForSource(): String =
        sourceControlPlaneBaseUrl
            ?.let(trustedRootsByControlPlane::get)
            ?: trustedRootNodeId

    fun trustedRootFor(baseUrl: String): String? =
        trustedRootsByControlPlane[baseUrl]
}
