package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.BlobUpload
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob
import com.cbgm.sparrow.feature.messaging.domain.repository.BlobRepository

/** Sends an encrypted blob to a node. */
class UploadBlobUseCase(
    private val repository: BlobRepository
) {
    suspend operator fun invoke(blob: BlobUpload): Result<StoredBlob> =
        repository.upload(blob)
}
