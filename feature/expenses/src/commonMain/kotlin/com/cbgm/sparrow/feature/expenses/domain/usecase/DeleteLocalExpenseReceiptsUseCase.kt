package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.expenseId
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteLocalAttachmentsUseCase
import kotlinx.coroutines.flow.first

/** Deletes the local receipt files of a group's expenses; the expense messages themselves stay. */
class DeleteLocalExpenseReceiptsUseCase(
    private val observeExpenses: ObserveExpensesUseCase,
    private val deleteLocalAttachments: DeleteLocalAttachmentsUseCase
) {
    suspend fun forGroup(groupId: String): Result<Unit> = delete(groupId) { true }

    suspend fun forBoard(groupId: String, boardId: String): Result<Unit> =
        delete(groupId) { expense -> expense.boardId == boardId }

    suspend fun forExpense(groupId: String, expenseId: String, keepReceiptId: String? = null): Result<Unit> =
        delete(groupId) { expense -> expense.expenseId == expenseId && expense.receipt?.id != keepReceiptId }

    private suspend fun delete(groupId: String, selection: (Expense) -> Boolean): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val receiptIds =
                observeExpenses(groupId).first()
                    .filter(selection)
                    .mapNotNullTo(mutableSetOf()) { expense -> expense.receipt?.id }
            if (receiptIds.isNotEmpty()) deleteLocalAttachments(receiptIds).getOrThrow()
        }
}
