package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.localFilePaths
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository

/** The user closed "Send to": the waiting share and its attachment copies are dropped. */
class DiscardPendingShareUseCase(
    private val pendingShares: PendingShareRepository,
    private val deleteMediaSelectionFiles: DeleteMediaSelectionFilesUseCase
) {
    suspend operator fun invoke() {
        val discarded = pendingShares.take() ?: return
        deleteMediaSelectionFiles(discarded.media.flatMap { it.localFilePaths })
    }
}
