package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveConversationPartsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The closed expense boards of a group. */
class ObserveExpenseBoardClosuresUseCase(
    private val observeConversationParts: ObserveConversationPartsUseCase
) {
    operator fun invoke(groupId: String): Flow<List<ExpenseBoardClosed>> =
        observeConversationParts(groupId, setOf(MessageAttachmentType.EXPENSE_BOARD_CLOSED))
            .map { partsByMessageId -> partsByMessageId.values.flatten().filterIsInstance<ExpenseBoardClosed>() }
}
