package com.cbgm.sparrow.feature.payment.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveConversationPartsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The payment transfers stored for a group. */
class ObservePaymentTransfersUseCase(
    private val observeConversationParts: ObserveConversationPartsUseCase
) {
    operator fun invoke(groupId: String): Flow<List<PaymentTransfer>> =
        observeConversationParts(groupId, setOf(MessageAttachmentType.PAYMENT_TRANSFER))
            .map { partsByMessageId -> partsByMessageId.values.flatten().filterIsInstance<PaymentTransfer>() }
}
