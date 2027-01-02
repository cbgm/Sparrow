package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.core.packet.message.MessageOperation
import com.cbgm.sparrow.core.packet.message.OperationMessage
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessagePlaintextRepository

/** Encrypts an edit, delete, reaction or poll operation as a new group event for the recipients. */
class EncryptGroupOperationUseCase(
    private val groupMessagePlaintextRepository: GroupMessagePlaintextRepository,
    private val encryptGroupPayload: EncryptGroupPayloadUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        operation: MessageOperation,
        recipients: List<String>
    ): Result<Map<String, GroupChatMessagePacket>> {
        val eventId = IdGenerator.generate(prefix = "group-operation")
        return encryptGroupPayload(
            groupId = groupId,
            messageId = eventId,
            sentAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
            plaintext = groupMessagePlaintextRepository.encodeOperation(OperationMessage(operation)),
            recipients = recipients,
            packetIdFor = { contactId -> "group-operation-$eventId-$contactId" }
        )
    }
}
