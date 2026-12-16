package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.BlobRepository

/** Deletes a blob at its node. */
class DeleteBlobUseCase(
    private val repository: BlobRepository
) {
    suspend operator fun invoke(
        nodeId: String,
        blobId: String,
        deleteCapability: String
    ): Result<Unit> =
        repository.delete(nodeId, blobId, deleteCapability)
}
