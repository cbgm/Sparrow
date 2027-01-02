package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.data.dto.FileTransferRequestDto
import com.cbgm.sparrow.feature.messaging.data.dto.FileTransferResponseDto
import io.ktor.client.request.request

/** How one transfer's requests go: through its circuit, made by [sessionNodeId], or directly when that is null. */
internal interface FileTransferRouteDataSource {
    val sessionNodeId: String?

    /** The HTTP address of [sessionNodeId], where a new blob is stored. */
    val sessionNodeBaseUrl: String?

    suspend fun request(request: FileTransferRequestDto): FileTransferResponseDto
}
