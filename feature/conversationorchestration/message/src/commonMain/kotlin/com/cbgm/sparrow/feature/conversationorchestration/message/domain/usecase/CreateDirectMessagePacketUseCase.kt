package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.PrepareOutgoingAttachmentsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredOutgoingMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessagePacketRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.GetMessageProfilePictureMetadataUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RequireLocalPhoneNumberUseCase
import com.cbgm.sparrow.protocol.packet.ChatMessagePacket
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

/** Builds a new packet for a persisted direct message. */
class CreateDirectMessagePacketUseCase(
    private val messageRepository: DirectMessageRepository,
    private val prepareOutgoingAttachments: PrepareOutgoingAttachmentsUseCase,
    private val directMessagePacketRepository: DirectMessagePacketRepository,
    private val requireLocalPhoneNumber: RequireLocalPhoneNumberUseCase,
    private val getMessageProfilePictureMetadata: GetMessageProfilePictureMetadataUseCase
) {
    /**
     * A message stored just now: its text is still in memory, its attachments are uploaded here (storing does not
     * upload them). The packet is linked to the message.
     */
    suspend operator fun invoke(stored: StoredOutgoingMessage): Result<ChatMessagePacket> =
        safeSuspendCall(logFailure = false) {
            val packet =
                directMessagePacketRepository.create(
                    messageId = stored.message.id,
                    text = stored.text,
                    parts = prepareOutgoingAttachments(stored.message.id).getOrThrow(),
                    replyToMessageId = stored.message.replyToMessageId,
                    senderPhoneNumber = requireLocalPhoneNumber().getOrThrow(),
                    profilePicture = getMessageProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
                ).getOrThrow()
            link(stored.message.id, packet, missingMessage = "Stored direct message was not found")
            packet
        }

    /** A failed message is retried because its previous packet is gone. The packet is linked to the message. */
    suspend fun forRetry(message: StoredMessage): Result<ChatMessagePacket> =
        safeSuspendCall(logFailure = false) {
            val packet = create(message)
            link(message.id, packet, missingMessage = "Message was not found")
            packet
        }

    /**
     * A waiting message is released. The caller stores the packet ID together with the message's new delivery
     * state.
     */
    suspend fun forRelease(message: StoredMessage): Result<ChatMessagePacket> =
        safeSuspendCall(logFailure = false) { create(message) }

    /**
     * A stored message's attachments may not be uploaded yet (an interrupted upload, or a message that waited for
     * authorization), so they are prepared first; the packet must never point at a blob that is not on a node. The
     * text is read before the parts, so preparing attachments happens only for readable messages.
     */
    private suspend fun create(message: StoredMessage): ChatMessagePacket =
        directMessagePacketRepository.create(
            messageId = message.id,
            text = messageRepository.findText(message.id).getOrThrow().orEmpty(),
            parts = prepareOutgoingAttachments(message.id).getOrThrow(),
            replyToMessageId = message.replyToMessageId,
            senderPhoneNumber = requireLocalPhoneNumber().getOrThrow(),
            profilePicture = getMessageProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
        ).getOrThrow()

    /** The message is loaded again because other workflows may have changed it since it was read. */
    private suspend fun link(messageId: String, packet: ChatMessagePacket, missingMessage: String) {
        val current = messageRepository.find(messageId).getOrThrow() ?: error(missingMessage)
        messageRepository.update(current.copy(packetId = packet.packetId)).getOrThrow()
    }
}
