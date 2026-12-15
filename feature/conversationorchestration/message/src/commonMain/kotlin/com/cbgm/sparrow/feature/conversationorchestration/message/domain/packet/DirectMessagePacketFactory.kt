package com.cbgm.sparrow.feature.conversationorchestration.message.domain.packet

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.protocol.packet.ChatMessagePacket
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

interface DirectMessagePacketFactory {
    /** A new packet with a fresh packet ID for an already persisted direct message. */
    suspend fun create(
        messageId: String,
        text: String,
        parts: List<MessagePart>,
        replyToMessageId: String?,
        senderPhoneNumber: String,
        profilePicture: ProfilePictureMetadata
    ): Result<ChatMessagePacket>
}
