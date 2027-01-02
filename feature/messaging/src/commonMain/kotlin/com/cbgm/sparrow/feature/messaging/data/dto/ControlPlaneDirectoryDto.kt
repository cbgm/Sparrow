package com.cbgm.sparrow.feature.messaging.data.dto

import kotlinx.serialization.Serializable

/** The directory's authenticated wire format, shared with the independent Python service. */
@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class DirectoryEnvelopeDto(
    val payload: DirectoryPayloadDto,
    val keyId: String,
    val signature: String
)

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class DirectoryPayloadDto(
    val protocol: String,
    val version: Long,
    val generatedAtEpochMilliseconds: Long,
    val validUntilEpochMilliseconds: Long,
    val controlPlanes: List<DirectoryPlaneDto>,
    val revokedControlPlaneIds: List<String>
)

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class DirectoryPlaneDto(
    val controlPlaneId: String,
    val baseUrl: String,
    val publicKey: String
)
