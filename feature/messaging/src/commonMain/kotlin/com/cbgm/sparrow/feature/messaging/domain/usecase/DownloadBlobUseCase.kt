package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.BlobRepository

/** Fetches the encrypted bytes of a blob from its node. */
class DownloadBlobUseCase(
    private val repository: BlobRepository
) {
    suspend operator fun invoke(
        nodeId: String,
        blobId: String,
        readCapability: String,
        ciphertextByteSize: Long
    ): Result<ByteArray> =
        repository.download(nodeId, blobId, readCapability, ciphertextByteSize)
}
