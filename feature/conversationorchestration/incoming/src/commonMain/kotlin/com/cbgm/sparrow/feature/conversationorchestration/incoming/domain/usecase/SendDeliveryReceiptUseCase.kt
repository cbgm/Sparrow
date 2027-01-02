package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.core.packet.DeliveryReceiptPacket
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.SendProtocolPacketUseCase

/** Confirms to the sender that a message arrived. Group receipts carry the recipient in their packet ID. */
class SendDeliveryReceiptUseCase(
    private val sendProtocolPacket: SendProtocolPacketUseCase
) {
    suspend fun toContact(contactId: String, messageId: String): Result<Unit> =
        enqueue(contactId, messageId, packetId = "delivery-receipt-$messageId")

    suspend fun toGroupMember(contactId: String, messageId: String): Result<Unit> =
        enqueue(contactId, messageId, packetId = "delivery-receipt-$messageId-$contactId")

    private suspend fun enqueue(contactId: String, messageId: String, packetId: String): Result<Unit> =
        sendProtocolPacket(
            contactId = contactId,
            packet =
                DeliveryReceiptPacket(
                    packetId = packetId,
                    messageId = messageId,
                    deliveredAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                )
        ).map { }
}
