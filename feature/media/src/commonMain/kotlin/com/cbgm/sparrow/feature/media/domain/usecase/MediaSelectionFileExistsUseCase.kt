package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

/** Whether the local copy of a picked or captured file still exists. */
class MediaSelectionFileExistsUseCase(
    private val files: MediaSelectionFileRepository
) {
    suspend operator fun invoke(localFilePath: String): Result<Boolean> = files.exists(localFilePath)
}
