package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

/** Deletes local copies left behind after the app was closed, except the ones drafts still use. */
class DeleteStaleMediaSelectionFilesUseCase(
    private val files: MediaSelectionFileRepository
) {
    suspend operator fun invoke(keepPaths: Set<String>): Result<Unit> = files.deleteStale(keepPaths)
}
