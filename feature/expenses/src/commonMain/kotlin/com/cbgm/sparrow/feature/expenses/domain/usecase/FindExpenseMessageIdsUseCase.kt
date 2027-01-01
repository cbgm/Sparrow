package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveConversationPartsUseCase
import kotlinx.coroutines.flow.first

/** The messages that hold the expenses of a board. */
class FindExpenseMessageIdsUseCase(
    private val observeConversationParts: ObserveConversationPartsUseCase
) {
    suspend operator fun invoke(groupId: String, boardId: String): Result<List<String>> =
        safeSuspendCall(logFailure = false) {
            observeConversationParts(groupId, setOf(MessageAttachmentType.EXPENSE))
                .first()
                .filterValues { parts -> parts.any { part -> part is Expense && part.boardId == boardId } }
                .keys
                .toList()
        }
}
