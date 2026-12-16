package com.cbgm.sparrow.feature.payment.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase

/** Fails for a message that carries a payment transfer: payment records cannot be deleted individually. */
class RequireMessageWithoutPaymentUseCase(
    private val getMessageParts: GetMessagePartsUseCase
) {
    suspend operator fun invoke(messageId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(getMessageParts(messageId).getOrThrow().none { it is PaymentTransfer }) {
                "Payment records cannot be deleted individually"
            }
        }
}
