package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository

/** The user picked the chat: the waiting share goes into that chat's composer when it opens. */
class AssignPendingShareUseCase(
    private val pendingShares: PendingShareRepository
) {
    operator fun invoke(conversationId: String) = pendingShares.assign(conversationId)
}
