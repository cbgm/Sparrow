package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

/** Deletes the local copy of one picked or captured file. */
class DeleteMediaSelectionFileUseCase(
    private val files: MediaSelectionFileRepository
) {
    suspend operator fun invoke(localFilePath: String): Result<Unit> = files.delete(localFilePath)
}
