package com.cbgm.sparrow.feature.messaging.data.dto

internal data class SignedDirectoryDownloadDto(
    val baseUrl: String,
    val publicKey: String,
    val keyId: String,
    val envelope: String
)
