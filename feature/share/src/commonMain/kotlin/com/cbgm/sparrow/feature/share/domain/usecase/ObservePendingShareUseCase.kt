package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The share still waiting for the user to pick a chat; null once a chat was picked or none waits. */
class ObservePendingShareUseCase(
    private val pendingShares: PendingShareRepository
) {
    operator fun invoke(): Flow<PendingShare?> =
        pendingShares.pending
            .map { share -> share?.takeIf { share.conversationId == null } }
            .distinctUntilChanged()
}
