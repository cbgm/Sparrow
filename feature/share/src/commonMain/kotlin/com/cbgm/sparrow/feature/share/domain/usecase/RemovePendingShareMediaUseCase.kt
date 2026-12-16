package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.localFilePaths
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository

/** The user took one attachment out of the share in "Send to"; its copy is deleted. */
class RemovePendingShareMediaUseCase(
    private val pendingShares: PendingShareRepository,
    private val deleteMediaSelectionFiles: DeleteMediaSelectionFilesUseCase
) {
    suspend operator fun invoke(mediaId: String) {
        val removed = pendingShares.removeMedia(mediaId) ?: return
        deleteMediaSelectionFiles(removed.localFilePaths)
    }
}
