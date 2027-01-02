package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.packet.OperationMessagePacket
import com.cbgm.sparrow.core.packet.message.MessageOperation
import com.cbgm.sparrow.core.packet.message.OperationMessage
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.SendProtocolPacketUseCase

/** Queues an edit, delete or reaction for the contact of a direct conversation. */
class SendDirectOperationUseCase(
    private val sendProtocolPacket: SendProtocolPacketUseCase
) {
    suspend operator fun invoke(contactId: String, operation: MessageOperation): Result<Unit> =
        sendProtocolPacket(
            contactId,
            OperationMessagePacket(
                packetId = IdGenerator.generate(prefix = "operation-packet"),
                message = OperationMessage(operation)
            )
        ).map { }
}
