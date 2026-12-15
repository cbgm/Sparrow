package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import kotlinx.coroutines.flow.Flow

/** The payment transfers stored for a group. */
class ObservePaymentTransfersUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    operator fun invoke(conversationId: String): Flow<List<PaymentTransfer>> = repository.observePaymentTransfers(conversationId)
}
