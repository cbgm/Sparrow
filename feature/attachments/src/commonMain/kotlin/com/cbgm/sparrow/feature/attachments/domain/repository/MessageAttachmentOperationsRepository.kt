package com.cbgm.sparrow.feature.attachments.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentMessageContext
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import kotlinx.coroutines.flow.Flow

/** Attachment persistence API; callers never access attachment DAOs or datasources. */
interface MessageAttachmentOperationsRepository {
    /** Stores an outgoing message's parts with their files; nothing is uploaded yet (`PrepareOutgoingAttachmentsUseCase` does that). */
    suspend fun persistOutgoing(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<List<MessagePart>>

    suspend fun persistIncoming(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<Unit>

    /** Synchronizes owner-provided names without exposing Chats or Contacts DAOs. */
    suspend fun updateConversationDisplayName(
        conversationId: String,
        displayName: String,
        isGroup: Boolean
    ): Result<Unit>

    suspend fun updateMessagePart(messageId: String, part: MessagePart): Result<Unit>

    suspend fun messageParts(messageId: String): Result<List<MessagePart>>

    suspend fun deleteForMessages(messageIds: List<String>): Result<Unit>

    /**
     * The stored parts of [types] in conversation [conversationId], by message ID in the order the messages were stored;
     * for example a group's expenses and payment transfers.
     */
    fun observeConversationParts(
        conversationId: String,
        types: Set<MessageAttachmentType>
    ): Flow<Map<String, List<MessagePart>>>
}
