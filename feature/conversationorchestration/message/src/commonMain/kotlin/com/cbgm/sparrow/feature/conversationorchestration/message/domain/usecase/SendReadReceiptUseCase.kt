package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.packet.ReadReceiptPacket
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.SendProtocolPacketUseCase

class SendReadReceiptUseCase(
    private val sendProtocolPacket: SendProtocolPacketUseCase
) {
    suspend operator fun invoke(messageId: String, contactId: String): Result<Unit> =
        sendProtocolPacket(
            contactId = contactId,
            packet =
                ReadReceiptPacket(
                    packetId = "read-receipt-$messageId",
                    messageId = messageId,
                    readAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                )
        ).map { }
}
