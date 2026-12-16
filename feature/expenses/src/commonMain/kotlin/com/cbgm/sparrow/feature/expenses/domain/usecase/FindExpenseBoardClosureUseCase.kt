package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import kotlinx.coroutines.flow.first

/** The closure of an expense board, if the board was closed. */
class FindExpenseBoardClosureUseCase(
    private val observeExpenseBoardClosures: ObserveExpenseBoardClosuresUseCase
) {
    suspend operator fun invoke(groupId: String, boardId: String): Result<ExpenseBoardClosed?> =
        safeSuspendCall(logFailure = false) {
            observeExpenseBoardClosures(groupId).first().firstOrNull { closure -> closure.boardId == boardId }
        }
}
