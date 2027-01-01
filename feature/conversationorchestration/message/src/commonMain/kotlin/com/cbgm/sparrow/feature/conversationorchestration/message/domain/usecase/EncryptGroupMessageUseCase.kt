package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.PrepareOutgoingAttachmentsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessagePlaintextRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository
import com.cbgm.sparrow.protocol.packet.GroupChatMessagePacket

/** Encrypts a stored group message for its recipients; every recipient gets its own packet ID. */
class EncryptGroupMessageUseCase(
    private val messageRepository: GroupMessageRepository,
    private val prepareOutgoingAttachments: PrepareOutgoingAttachmentsUseCase,
    private val groupMessagePlaintextRepository: GroupMessagePlaintextRepository,
    private val encryptGroupPayload: EncryptGroupPayloadUseCase
) {
    /** A message stored earlier: its text is loaded again and its attachments are prepared for upload. */
    suspend operator fun invoke(
        message: StoredMessage,
        recipients: List<String>
    ): Result<Map<String, GroupChatMessagePacket>> =
        safeSuspendCall(logFailure = false) {
            invoke(
                message = message,
                text = messageRepository.findText(message.id).getOrThrow().orEmpty(),
                parts = prepareOutgoingAttachments(message.id).getOrThrow(),
                recipients = recipients
            ).getOrThrow()
        }

    suspend operator fun invoke(
        message: StoredMessage,
        text: String,
        parts: List<MessagePart>,
        recipients: List<String>
    ): Result<Map<String, GroupChatMessagePacket>> =
        encryptGroupPayload(
            groupId = message.conversationId,
            messageId = message.id,
            sentAtEpochMilliseconds = message.createdAtEpochMilliseconds,
            plaintext = groupMessagePlaintextRepository.encodeMessage(
                messageId = message.id,
                text = text,
                parts = parts,
                replyToMessageId = message.replyToMessageId
            ),
            recipients = recipients,
            packetIdFor = { contactId -> "group-message-${message.id}-$contactId" }
        )
}
