package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.feature.share.domain.model.SharedContent
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository
import kotlinx.coroutines.flow.first

/**
 * A chat opens: the share picked for it is handed over once all its attachments are copied, and the copies now
 * belong to that chat's draft. Null when no share goes to this chat.
 */
class TakePendingShareUseCase(
    private val pendingShares: PendingShareRepository
) {
    suspend operator fun invoke(conversationId: String): SharedContent? {
        pendingShares.pending.first { share -> share == null || share.conversationId != conversationId || share.isReady }
        return pendingShares.takeFor(conversationId)
    }
}
