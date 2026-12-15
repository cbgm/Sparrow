package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.Flow

/** The expenses stored for a group. */
class ObserveExpensesUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    operator fun invoke(conversationId: String): Flow<List<Expense>> = repository.observeExpenses(conversationId)
}
