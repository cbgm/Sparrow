package com.cbgm.sparrow.feature.chats.data.direct.mapper

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.crypto.transport.TransportEncryptionMode
import com.cbgm.sparrow.data.database.entity.MessageEntity
import com.cbgm.sparrow.data.database.model.ConversationWithMessagesDto
import com.cbgm.sparrow.feature.chats.data.group.mapper.toChatMessageType
import com.cbgm.sparrow.feature.chats.domain.model.MessageReaction
import com.cbgm.sparrow.feature.chats.domain.model.MessageSecurity
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectConversation
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectMessage
import com.cbgm.sparrow.feature.chats.domain.model.notes.NotesChat

internal fun ConversationWithMessagesDto.toDirectConversation(
    partsByMessageId: Map<String, List<MessagePart>> = emptyMap(),
    reactionsByMessageId: Map<String, List<MessageReaction>> = emptyMap()
): DirectConversation =
    DirectConversation(
        id = conversation.id,
        contactId = requireNotNull(conversation.contactId) { "Direct conversation has no contact" },
        messages =
            messages
                .sortedBy(MessageEntity::createdAtEpochMilliseconds)
                .map { message ->
                    message.toDirectMessage(
                        contactId = requireNotNull(conversation.contactId),
                        messageParts = partsByMessageId[message.id].orEmpty(),
                        reactions = reactionsByMessageId[message.id].orEmpty()
                    )
                },
        unreadCount =
            messages.count { message ->
                !message.isMine &&
                    !message.readReceiptSent &&
                    message.contentStatus == MessageContentStatus.READABLE.name
            }
    )

/** Notes are own messages without a contact; they have no reactions. */
internal fun ConversationWithMessagesDto.toNotesChat(
    partsByMessageId: Map<String, List<MessagePart>> = emptyMap()
): NotesChat =
    NotesChat(
        id = conversation.id,
        notes =
            messages
                .sortedBy(MessageEntity::createdAtEpochMilliseconds)
                .map { message ->
                    message.toDirectMessage(
                        contactId = "",
                        messageParts = partsByMessageId[message.id].orEmpty(),
                        reactions = emptyList()
                    )
                }
    )

private fun MessageEntity.toDirectMessage(
    contactId: String,
    messageParts: List<MessagePart>,
    reactions: List<MessageReaction>
): DirectMessage =
    DirectMessage(
        id = id,
        contactId = contactId,
        isMine = isMine,
        timestamp = createdAtEpochMilliseconds,
        security = transportMode.toMessageSecurity(),
        contentStatus = contentStatus.toMessageContentStatus(),
        deliveryStatus =
            if (isMine) {
                deliveryStatus.toMessageDeliveryStatus()
            } else {
                MessageDeliveryStatus.NOT_APPLICABLE
            },
        replyToMessageId = replyToMessageId,
        type = transportMode.toChatMessageType(),
        reactions = reactions,
        parts = messageParts
    )

private fun String.toMessageSecurity(): MessageSecurity =
    if (this == TransportEncryptionMode.SEALED_BOX.name) {
        MessageSecurity.END_TO_END_ENCRYPTED
    } else {
        MessageSecurity.INSECURE
    }

private fun String.toMessageContentStatus(): MessageContentStatus =
    MessageContentStatus.entries.firstOrNull { it.name == this }
        ?: MessageContentStatus.INVALID_PACKET

internal fun String.toMessageDeliveryStatus(): MessageDeliveryStatus =
    MessageDeliveryStatus.entries.firstOrNull { it.name == this }
        ?: MessageDeliveryStatus.NOT_APPLICABLE
