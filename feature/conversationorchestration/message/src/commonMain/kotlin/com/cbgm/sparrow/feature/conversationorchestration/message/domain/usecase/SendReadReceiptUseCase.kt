package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.ReadReceiptPacket

class SendReadReceiptUseCase(
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase
) {
    suspend operator fun invoke(messageId: String, contactId: String): Result<Unit> =
        enqueueProtocolPacket(
            contactId = contactId,
            packet =
                ReadReceiptPacket(
                    packetId = "read-receipt-$messageId",
                    messageId = messageId,
                    readAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                )
        ).map { }
}
