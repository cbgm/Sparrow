package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveConversationPartsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The expenses stored for a group, in the order their messages were stored. */
class ObserveExpensesUseCase(
    private val observeConversationParts: ObserveConversationPartsUseCase
) {
    operator fun invoke(groupId: String): Flow<List<Expense>> =
        observeConversationParts(groupId, setOf(MessageAttachmentType.EXPENSE))
            .map { partsByMessageId -> partsByMessageId.values.flatten().filterIsInstance<Expense>() }
}
