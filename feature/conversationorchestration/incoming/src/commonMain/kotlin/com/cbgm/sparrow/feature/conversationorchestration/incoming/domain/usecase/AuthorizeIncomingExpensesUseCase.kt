package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseMemberId
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransferPolicy
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveExpenseBoardClosuresUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveExpensesUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObservePaymentTransfersUseCase
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.error.rejectInvalid
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.policy.IncomingExpensePolicy
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupTransportRoutingMembersUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupAdministrationUseCase
import kotlinx.coroutines.flow.first

class AuthorizeIncomingExpensesUseCase(
    private val getGroupTransportRoutingMembers: GetGroupTransportRoutingMembersUseCase,
    private val observeGroupAdministration: ObserveGroupAdministrationUseCase,
    private val observeExpenseBoardClosures: ObserveExpenseBoardClosuresUseCase,
    private val observeExpenses: ObserveExpensesUseCase,
    private val observePaymentTransfers: ObservePaymentTransfersUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        senderContactId: String,
        parts: List<MessagePart>
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        val expenses = parts.filterIsInstance<Expense>()
        val transfers = parts.filterIsInstance<PaymentTransfer>()
        if (expenses.isEmpty() && transfers.isEmpty()) return@safeSuspendCall

        val senderKey = getGroupTransportRoutingMembers(groupId).getOrThrow().orEmpty()
            .firstOrNull { it.contactId == senderContactId }
            ?.signingPublicKey
            ?: error("Expense sender is not a group member")
        val senderId = ExpenseMemberId.fromSigningPublicKey(senderKey)
        val senderIsAdmin = senderContactId in observeGroupAdministration(groupId).first().adminContactIds
        val stored = observeExpenses(groupId).first()
        val closedBoardIds =
            observeExpenseBoardClosures(groupId).first().mapTo(mutableSetOf()) { it.boardId }

        val storedTransfers = if (transfers.isEmpty()) emptyList() else observePaymentTransfers(groupId).first()
        rejectInvalid {
            transfers.forEach { event ->
                require(storedTransfers.none { it.id == event.id && it != event }) { "Conflicting payment event" }
                require(event.boardId !in closedBoardIds) { "Payment belongs to a closed expense board" }
                PaymentTransferPolicy.requireActor(event, senderId)
            }
            expenses.forEach { expense ->
                require(expense.boardId !in closedBoardIds) { "Expense belongs to a closed expense board" }
                IncomingExpensePolicy.requireAuthorized(expense, stored, senderId, senderIsAdmin)
            }
        }
    }
}
