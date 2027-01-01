package com.cbgm.sparrow.feature.messaging.data.dto

import io.ktor.client.request.request
import io.ktor.http.contentType

/** One request of a file transfer; [url] is the blob node's address. */
internal class FileTransferRequestDto(
    val method: String,
    val url: String,
    val bearerToken: String? = null,
    val contentType: String? = null,
    val body: ByteArray = ByteArray(0)
)

internal class FileTransferResponseDto(
    val status: Int,
    val body: ByteArray
) {
    val isSuccess: Boolean get() = status in HTTP_SUCCESS
}

private val HTTP_SUCCESS = 200..299
