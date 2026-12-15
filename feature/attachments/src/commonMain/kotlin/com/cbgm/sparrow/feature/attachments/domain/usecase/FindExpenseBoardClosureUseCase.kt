package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.first

/** The closure of an expense board, if the board was closed. */
class FindExpenseBoardClosureUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(groupId: String, boardId: String): Result<ExpenseBoardClosed?> =
        safeSuspendCall(logFailure = false) {
            repository.observeExpenseBoardClosures(groupId).first().firstOrNull { closure -> closure.boardId == boardId }
        }
}
