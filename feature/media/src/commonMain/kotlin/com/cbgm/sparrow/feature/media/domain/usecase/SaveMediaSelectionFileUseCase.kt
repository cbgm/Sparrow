package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

/** Keeps a picked or recorded file in private app storage until it is sent. */
class SaveMediaSelectionFileUseCase(
    private val files: MediaSelectionFileRepository
) {
    suspend operator fun invoke(
        id: String,
        bytes: ByteArray,
        previewBytes: ByteArray?
    ): Result<StoredMediaSelectionPaths> = files.save(id, bytes, previewBytes)
}
