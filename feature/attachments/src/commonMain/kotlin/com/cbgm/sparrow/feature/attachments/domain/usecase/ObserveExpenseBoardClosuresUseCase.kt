package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.Flow

/** The closed expense boards of a group. */
class ObserveExpenseBoardClosuresUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    operator fun invoke(conversationId: String): Flow<List<ExpenseBoardClosed>> =
        repository.observeExpenseBoardClosures(conversationId)
}
