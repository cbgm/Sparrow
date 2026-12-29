package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.expenseId
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import kotlinx.coroutines.flow.first

/** Deletes the receipts that received expense revisions and board closures make obsolete. */
class DeleteReplacedExpenseReceiptsUseCase(
    private val observeExpenses: ObserveExpensesUseCase,
    private val deleteLocalExpenseReceipts: DeleteLocalExpenseReceiptsUseCase
) {
    suspend operator fun invoke(groupId: String, parts: List<MessagePart>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val revisions = parts.mapNotNull { it as? Expense }.filter { it.revisionOf != null }
            if (revisions.isNotEmpty()) {
                val stored = observeExpenses(groupId).first()
                revisions.forEach { revision ->
                    val newestStored =
                        stored.filter { it.expenseId == revision.expenseId }
                            .maxOfOrNull { it.revisionTime() } ?: 0L
                    if (revision.revisionTime() >= newestStored) {
                        deleteLocalExpenseReceipts.forExpense(
                            groupId = groupId,
                            expenseId = revision.expenseId,
                            keepReceiptId = revision.receipt?.id
                        ).getOrThrow()
                    }
                }
            }
            parts.mapNotNull { it as? ExpenseBoardClosed }.forEach { closure ->
                deleteLocalExpenseReceipts.forBoard(groupId, closure.boardId).getOrThrow()
            }
        }

    private fun Expense.revisionTime(): Long = deletedAtEpochMilliseconds ?: editedAtEpochMilliseconds ?: 0L
}
