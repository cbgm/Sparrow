package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

/** Deletes the local copies of picked or captured media, for example when a selection is discarded. */
class DeleteMediaSelectionFilesUseCase(
    private val files: MediaSelectionFileRepository
) {
    suspend operator fun invoke(localFilePaths: Collection<String>) {
        localFilePaths.distinct().forEach { path -> files.delete(path) }
    }
}
