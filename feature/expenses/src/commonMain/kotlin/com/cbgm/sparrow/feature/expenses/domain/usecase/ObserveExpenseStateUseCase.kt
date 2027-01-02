package com.cbgm.sparrow.feature.expenses.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveConversationPartsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A group's expenses and payment transfers in creation order; the caller decides which board they belong to. */
class ObserveExpenseStateUseCase(
    private val observeConversationParts: ObserveConversationPartsUseCase
) {
    operator fun invoke(groupId: String): Flow<List<MessagePart>> =
        observeConversationParts(groupId, setOf(MessageAttachmentType.EXPENSE, MessageAttachmentType.PAYMENT_TRANSFER))
            .map { partsByMessageId ->
                partsByMessageId.values.flatten().filter { part -> part is Expense || part is PaymentTransfer }
            }
}
