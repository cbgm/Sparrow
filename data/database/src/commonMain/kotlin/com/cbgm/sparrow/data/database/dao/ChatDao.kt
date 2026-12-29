package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.ConversationEntity
import com.cbgm.sparrow.data.database.entity.ConversationParticipantEntity
import com.cbgm.sparrow.data.database.entity.MessageEntity
import com.cbgm.sparrow.data.database.entity.MessagePartEntity
import com.cbgm.sparrow.data.database.entity.MessageRecipientStateEntity
import com.cbgm.sparrow.data.database.entity.MessageTextEntity
import com.cbgm.sparrow.data.database.model.ConversationSummaryDto
import com.cbgm.sparrow.data.database.model.ConversationWithMessagesDto
import com.cbgm.sparrow.data.database.model.MessageCursorDto
import com.cbgm.sparrow.data.database.model.UnreadIncomingMessageDto
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT EXISTS(SELECT 1 FROM conversations)")
    suspend fun hasConversations(): Boolean

    @Query(
        """
        SELECT *
        FROM conversations
        WHERE contactId = :contactId
        LIMIT 1
        """
    )
    suspend fun findConversationByContactId(contactId: String): ConversationEntity?

    @Query("SELECT contactId FROM conversations WHERE type = 'DIRECT' AND contactId IS NOT NULL")
    suspend fun findDirectConversationContactIds(): List<String>

    @Upsert
    suspend fun upsertConversation(conversation: ConversationEntity)

    /**
     * Upserts [conversation] but keeps the unseen count of a stored row, and its visibility when [keepVisibility]
     * is set, so a repeated write never resets what the user has not read or has hidden.
     */
    @Transaction
    suspend fun upsertConversationKeepingLocalState(conversation: ConversationEntity, keepVisibility: Boolean) {
        val existing = findConversationById(conversation.id)
        upsertConversation(
            conversation.copy(
                unseenLocalMessageCount = existing?.unseenLocalMessageCount ?: conversation.unseenLocalMessageCount,
                isVisible = existing?.isVisible?.takeIf { keepVisibility } ?: conversation.isVisible
            )
        )
    }

    @Upsert
    suspend fun upsertConversationParticipant(participant: ConversationParticipantEntity)

    @Upsert
    suspend fun upsertConversationParticipants(participants: List<ConversationParticipantEntity>)

    @Query("DELETE FROM conversation_participants WHERE conversationId = :conversationId")
    suspend fun deleteConversationParticipants(conversationId: String)

    @Query(
        """
        DELETE FROM conversation_participants
        WHERE conversationId = :conversationId
          AND contactId = :contactId
        """
    )
    suspend fun deleteConversationParticipant(
        conversationId: String,
        contactId: String
    )

    @Query(
        """
        UPDATE conversation_participants
        SET role = :role
        WHERE conversationId = :conversationId
          AND contactId = :contactId
        """
    )
    suspend fun updateConversationParticipantRole(
        conversationId: String,
        contactId: String,
        role: String
    ): Int

    @Transaction
    suspend fun replaceConversationParticipants(
        conversationId: String,
        participants: List<ConversationParticipantEntity>
    ) {
        deleteConversationParticipants(conversationId)
        if (participants.isNotEmpty()) {
            upsertConversationParticipants(participants)
        }
    }

    @Transaction
    suspend fun replaceConversationParticipantsWithMessages(
        conversationId: String,
        participants: List<ConversationParticipantEntity>,
        messages: List<MessageEntity>
    ) {
        deleteConversationParticipants(conversationId)
        if (participants.isNotEmpty()) {
            upsertConversationParticipants(participants)
        }
        messages.forEach { message -> upsertMessage(message) }
    }

    @Transaction
    suspend fun applyLocalGroupRemoval(message: MessageEntity, text: String) {
        upsertMessageWithText(message, text)
        deleteConversationParticipants(message.conversationId)
        updateConversationTimestamp(
            conversationId = message.conversationId,
            timestamp = message.createdAtEpochMilliseconds
        )
    }

    @Transaction
    suspend fun createGroupConversation(
        conversation: ConversationEntity,
        participants: List<ConversationParticipantEntity>
    ) {
        upsertConversation(conversation)
        upsertConversationParticipants(participants)
    }

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    fun observeConversationById(conversationId: String): Flow<ConversationEntity?>

    @Transaction
    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    fun observeConversationWithMessagesById(conversationId: String): Flow<ConversationWithMessagesDto?>

    /*
     * observeConversationWithMessagesById() loads the *entire* message
     * history for a conversation via an unbounded @Relation, and Room's
     * Flow invalidation is table-scoped - so every delivery/read-receipt
     * status change on any message re-triggers a full reload of the whole
     * history. This bounded query lets callers combine a lightweight
     * conversation Flow with only the most recent N messages instead, so
     * repeated status updates stay cheap regardless of how long the
     * conversation has gotten.
     */
    @Query(
        """
        SELECT * FROM messages
        WHERE conversationId = :conversationId
        ORDER BY createdAtEpochMilliseconds DESC, id DESC
        LIMIT :limit
        """
    )
    fun observeRecentMessages(conversationId: String, limit: Int): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE conversationId = :conversationId
          AND (
              createdAtEpochMilliseconds > :fromTimestamp
              OR (
                  createdAtEpochMilliseconds = :fromTimestamp
                  AND id >= :fromMessageId
              )
          )
        ORDER BY createdAtEpochMilliseconds DESC, id DESC
        """
    )
    fun observeMessagesFromCursor(
        conversationId: String,
        fromTimestamp: Long,
        fromMessageId: String
    ): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT id, createdAtEpochMilliseconds
        FROM messages
        WHERE conversationId = :conversationId
        ORDER BY createdAtEpochMilliseconds DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun findRecentMessageCursors(
        conversationId: String,
        limit: Int
    ): List<MessageCursorDto>

    @Query(
        """
        SELECT id, createdAtEpochMilliseconds
        FROM messages
        WHERE conversationId = :conversationId
        ORDER BY createdAtEpochMilliseconds DESC, id DESC
        """
    )
    fun observeMessageCursors(conversationId: String): Flow<List<MessageCursorDto>>

    @Query(
        """
        SELECT id, createdAtEpochMilliseconds
        FROM messages
        WHERE conversationId = :conversationId
          AND (
              createdAtEpochMilliseconds < :beforeTimestamp
              OR (
                  createdAtEpochMilliseconds = :beforeTimestamp
                  AND id < :beforeMessageId
              )
          )
        ORDER BY createdAtEpochMilliseconds DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun findMessageCursorsBefore(
        conversationId: String,
        beforeTimestamp: Long,
        beforeMessageId: String,
        limit: Int
    ): List<MessageCursorDto>

    @Query(
        """
        SELECT id, createdAtEpochMilliseconds
        FROM messages
        WHERE conversationId = :conversationId
          AND id = :messageId
        LIMIT 1
        """
    )
    suspend fun findMessageCursor(
        conversationId: String,
        messageId: String
    ): MessageCursorDto?

    @Query(
        """
        SELECT * FROM messages
        WHERE conversationId = :conversationId
          AND transportMode IN (:transportModes)
        ORDER BY createdAtEpochMilliseconds ASC, id ASC
        """
    )
    fun observeMessagesByTransportModes(
        conversationId: String,
        transportModes: List<String>
    ): Flow<List<MessageEntity>>

    @Query("SELECT * FROM conversation_participants WHERE conversationId = :conversationId")
    fun observeConversationParticipants(conversationId: String): Flow<List<ConversationParticipantEntity>>

    @Query("SELECT * FROM conversation_participants WHERE conversationId = :conversationId")
    suspend fun findConversationParticipants(conversationId: String): List<ConversationParticipantEntity>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    suspend fun findConversationById(conversationId: String): ConversationEntity?

    @Query(
        """
        SELECT EXISTS(
            SELECT 1
            FROM messages
            WHERE conversationId = :conversationId
              AND transportMode = :transportMode
        )
        """
    )
    suspend fun hasMessageWithTransportMode(
        conversationId: String,
        transportMode: String
    ): Boolean

    @Query(
        """
        SELECT createdAtEpochMilliseconds
        FROM messages
        WHERE conversationId = :conversationId
          AND transportMode = :transportMode
        ORDER BY createdAtEpochMilliseconds DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun findMessageTimestampByTransportMode(
        conversationId: String,
        transportMode: String
    ): Long?

    @Query(
        """
        SELECT EXISTS(
            SELECT 1
            FROM messages
            WHERE conversationId = :conversationId
        )
        """
    )
    suspend fun hasMessages(conversationId: String): Boolean

    @Upsert
    suspend fun upsertMessage(message: MessageEntity)

    /**
     * Moves a message to [deliveryStatus] with a new packet only while it is still in [expectedStatus]; a deleted
     * or concurrently changed message stays as it is. Returns the number of updated rows.
     */
    @Query(
        """
        UPDATE messages
        SET packetId = :packetId,
            transportMode = :transportMode,
            deliveryStatus = :deliveryStatus
        WHERE id = :messageId
          AND deliveryStatus = :expectedStatus
        """
    )
    suspend fun updateMessagePacketIfStatus(
        messageId: String,
        expectedStatus: String,
        packetId: String,
        transportMode: String,
        deliveryStatus: String
    ): Int

    @Upsert
    suspend fun upsertMessagePart(part: MessagePartEntity)

    @Upsert
    suspend fun upsertMessageText(text: MessageTextEntity)

    @Query("DELETE FROM message_parts WHERE id = :messageId AND type = 'TEXT'")
    suspend fun deleteMessageTextPart(messageId: String)

    @Transaction
    suspend fun replaceMessageText(messageId: String, text: String, editedAtEpochMilliseconds: Long? = null) {
        deleteMessageTextPart(messageId)
        if (text.isBlank()) return
        upsertMessagePart(
            MessagePartEntity(
                id = messageId,
                messageId = messageId,
                position = 0,
                type = "TEXT"
            )
        )
        upsertMessageText(
            MessageTextEntity(
                partId = messageId,
                text = text,
                editedAtEpochMilliseconds = editedAtEpochMilliseconds
            )
        )
    }

    /**
     * Replaces the text only when [editedAtEpochMilliseconds] is later than the stored edit, so edits that
     * arrive out of order keep the newest text. Returns whether the text was replaced.
     */
    @Transaction
    suspend fun replaceMessageTextIfNewer(messageId: String, text: String, editedAtEpochMilliseconds: Long): Boolean {
        val storedEditedAt = findMessageTextEditedAt(messageId)
        if (storedEditedAt != null && editedAtEpochMilliseconds <= storedEditedAt) return false
        replaceMessageText(messageId, text, editedAtEpochMilliseconds)
        return true
    }

    @Query(
        """
        SELECT message_text.editedAtEpochMilliseconds
        FROM message_parts
        INNER JOIN message_text ON message_text.partId = message_parts.id
        WHERE message_parts.messageId = :messageId
          AND message_parts.type = 'TEXT'
        LIMIT 1
        """
    )
    suspend fun findMessageTextEditedAt(messageId: String): Long?

    @Transaction
    suspend fun upsertMessageWithText(message: MessageEntity, text: String) {
        upsertMessage(message)
        replaceMessageText(message.id, text)
    }

    @Query(
        """
        SELECT message_text.text
        FROM message_parts
        INNER JOIN message_text ON message_text.partId = message_parts.id
        WHERE message_parts.messageId = :messageId
          AND message_parts.type = 'TEXT'
        LIMIT 1
        """
    )
    suspend fun findMessageText(messageId: String): String?

    @Query(
        """
        SELECT message_parts.*
        FROM message_parts
        INNER JOIN message_text ON message_text.partId = message_parts.id
        WHERE message_parts.messageId IN (:messageIds)
          AND message_parts.type = 'TEXT'
        ORDER BY message_parts.messageId ASC, message_parts.position ASC
        """
    )
    fun observeTextPartEntitiesByMessageIds(messageIds: List<String>): Flow<List<MessagePartEntity>>

    @Query(
        """
        SELECT message_text.*
        FROM message_text
        INNER JOIN message_parts ON message_parts.id = message_text.partId
        WHERE message_parts.messageId IN (:messageIds)
          AND message_parts.type = 'TEXT'
        """
    )
    fun observeTextEntitiesByMessageIds(messageIds: List<String>): Flow<List<MessageTextEntity>>

    @Query(
        """
        SELECT messages.*
        FROM messages
        INNER JOIN conversations ON conversations.id = messages.conversationId
        WHERE conversations.type = 'DIRECT'
          AND conversations.contactId = :contactId
          AND messages.isMine = 1
          AND messages.deliveryStatus = :deliveryStatus
        ORDER BY messages.createdAtEpochMilliseconds ASC, messages.id ASC
        """
    )
    suspend fun findDirectMessagesByContactAndDeliveryStatus(
        contactId: String,
        deliveryStatus: String
    ): List<MessageEntity>

    /** Queued outgoing direct messages whose packet never reached the outbox, e.g. after a crash mid-send. */
    @Query(
        """
        SELECT messages.*
        FROM messages
        INNER JOIN conversations ON conversations.id = messages.conversationId
        WHERE conversations.type = 'DIRECT'
          AND messages.isMine = 1
          AND messages.deliveryStatus = 'QUEUED'
          AND messages.createdAtEpochMilliseconds < :createdBefore
          AND (
            messages.packetId IS NULL
            OR messages.packetId NOT IN (SELECT protocol_outbox.packetId FROM protocol_outbox)
          )
        ORDER BY messages.createdAtEpochMilliseconds ASC, messages.id ASC
        """
    )
    suspend fun findDirectMessagesAwaitingOutbox(createdBefore: Long): List<MessageEntity>

    /** Failed outgoing direct messages that never got a packet, e.g. because an attachment could not be uploaded yet. */
    @Query(
        """
        SELECT messages.*
        FROM messages
        INNER JOIN conversations ON conversations.id = messages.conversationId
        WHERE conversations.type = 'DIRECT'
          AND messages.isMine = 1
          AND messages.deliveryStatus = 'FAILED'
          AND messages.packetId IS NULL
        ORDER BY messages.createdAtEpochMilliseconds ASC, messages.id ASC
        """
    )
    suspend fun findUnsentDirectMessages(): List<MessageEntity>

    @Query(
        """
        SELECT messages.*
        FROM messages
        INNER JOIN conversations ON conversations.id = messages.conversationId
        WHERE conversations.type = 'DIRECT'
          AND messages.isMine = 1
          AND messages.deliveryStatus = :deliveryStatus
        ORDER BY messages.createdAtEpochMilliseconds ASC, messages.id ASC
        """
    )
    fun observeDirectMessagesByDeliveryStatus(deliveryStatus: String): Flow<List<MessageEntity>>

    @Query("DELETE FROM messages WHERE id IN (:messageIds)")
    suspend fun deleteMessagesByIds(messageIds: List<String>)

    @Query(
        """
        UPDATE conversations
        SET updatedAtEpochMilliseconds = COALESCE(
            (
                SELECT MAX(messages.createdAtEpochMilliseconds)
                FROM messages
                WHERE messages.conversationId = :conversationId
            ),
            createdAtEpochMilliseconds
        )
        WHERE id = :conversationId
        """
    )
    suspend fun refreshConversationTimestampFromMessages(conversationId: String)

    @Transaction
    suspend fun deleteMessagesAndRefreshConversations(messages: List<MessageEntity>) {
        if (messages.isEmpty()) return

        deleteMessagesByIds(messages.map(MessageEntity::id))
        messages
            .map(MessageEntity::conversationId)
            .distinct()
            .forEach { conversationId -> refreshConversationTimestampFromMessages(conversationId) }
    }

    @Upsert
    suspend fun upsertMessageRecipientStates(states: List<MessageRecipientStateEntity>)

    @Transaction
    suspend fun upsertOutgoingGroupMessage(
        message: MessageEntity,
        text: String,
        recipientStates: List<MessageRecipientStateEntity>,
        timestamp: Long
    ) {
        upsertMessageWithText(message, text)
        upsertMessageRecipientStates(recipientStates)
        updateConversationTimestamp(message.conversationId, timestamp)
    }

    /**
     * Atomically creates/reuses the conversation and stores an incoming
     * message. This guarantees that the recipient's chat list can observe
     * the conversation as soon as the first message arrives.
     */
    @Transaction
    suspend fun upsertIncomingChatMessage(
        conversation: ConversationEntity,
        message: MessageEntity,
        text: String,
        timestamp: Long,
        participant: ConversationParticipantEntity? = null
    ) {
        upsertConversation(
            conversation = conversation
        )

        participant?.let { upsertConversationParticipant(it) }

        upsertMessageWithText(
            message = message,
            text = text
        )

        updateConversationTimestamp(
            conversationId = conversation.id,
            timestamp = timestamp
        )
    }

    @Query(
        """
        UPDATE conversations
        SET updatedAtEpochMilliseconds = :timestamp
        WHERE id = :conversationId
        """
    )
    suspend fun updateConversationTimestamp(
        conversationId: String,
        timestamp: Long
    )

    @Transaction
    @Query(
        """
        SELECT *
        FROM conversations
        WHERE contactId = :contactId
        LIMIT 1
        """
    )
    fun observeConversationByContactId(contactId: String): Flow<ConversationWithMessagesDto?>

    @Query(
        """
    SELECT
        conversations.id AS conversationId,
        conversations.contactId AS contactId,
        COALESCE(
            NULLIF(TRIM(contacts.displayName), ''),
            (
                SELECT preferred_number.value
                FROM contact_phone_numbers AS preferred_number
                WHERE preferred_number.id = contacts.preferredPhoneNumberId
            ),
            (
                SELECT any_number.value
                FROM contact_phone_numbers AS any_number
                WHERE any_number.contactId = contacts.id
                LIMIT 1
            )
        ) AS contactName,
        conversations.type AS conversationType,
        group_metadata.title AS conversationTitle,
        (
            SELECT COUNT(*)
            FROM conversation_participants
            WHERE conversation_participants.conversationId = conversations.id
        ) AS participantCount,
        (
            SELECT message_text.text
            FROM messages AS latest_message
            INNER JOIN message_parts
                ON message_parts.messageId = latest_message.id
                AND message_parts.type = 'TEXT'
            INNER JOIN message_text ON message_text.partId = message_parts.id
            WHERE latest_message.conversationId = conversations.id
              AND latest_message.transportMode != :localMembershipStartedTransportMode
              AND latest_message.transportMode != :contactPhoneNumberChangedTransportMode
            ORDER BY latest_message.createdAtEpochMilliseconds DESC, latest_message.id DESC
            LIMIT 1
        ) AS lastMessageText,
        (
            SELECT message_parts.type
            FROM message_parts
            WHERE message_parts.messageId = (
                SELECT messages.id
                FROM messages
                WHERE messages.conversationId = conversations.id
                  AND messages.transportMode != :localMembershipStartedTransportMode
                  AND messages.transportMode != :contactPhoneNumberChangedTransportMode
                ORDER BY messages.createdAtEpochMilliseconds DESC, messages.id DESC
                LIMIT 1
            )
              AND message_parts.type != 'TEXT'
            ORDER BY message_parts.position ASC
            LIMIT 1
        ) AS lastMessageAttachmentType,
        (
            SELECT messages.createdAtEpochMilliseconds
            FROM messages
            WHERE messages.conversationId = conversations.id
              AND messages.transportMode != :localMembershipStartedTransportMode
              AND messages.transportMode != :contactPhoneNumberChangedTransportMode
            ORDER BY messages.createdAtEpochMilliseconds DESC, messages.id DESC
            LIMIT 1
        ) AS lastMessageTimestamp,
        (
            (
                SELECT COUNT(*)
                FROM messages
                WHERE messages.conversationId = conversations.id
                  AND messages.isMine = 0
                  AND messages.readReceiptSent = 0
                  AND messages.contentStatus = 'READABLE'
            ) + conversations.unseenLocalMessageCount
        ) AS unreadCount,
        conversations.updatedAtEpochMilliseconds AS updatedAtEpochMilliseconds,
        EXISTS (
            SELECT 1
            FROM contact_public_identities
            WHERE contact_public_identities.contactId = conversations.contactId
              AND contact_public_identities.keyExchangeStatus = 'MUTUAL'
              AND contact_public_identities.verificationStatus = 'VERIFIED'
              AND contact_public_identities.verifiedByContact = 1
        ) AS isMutuallyVerified,
        conversation_drafts.text AS draftText,
        (
            SELECT COUNT(*)
            FROM conversation_draft_media
            WHERE conversation_draft_media.conversationId = conversations.id
        ) AS draftMediaCount,
        (
            SELECT conversation_draft_media.kind
            FROM conversation_draft_media
            WHERE conversation_draft_media.conversationId = conversations.id
            ORDER BY conversation_draft_media.position ASC
            LIMIT 1
        ) AS draftFirstMediaKind,
        poll_drafts.question AS pollDraftQuestion
    FROM conversations
    LEFT JOIN contacts ON contacts.id = conversations.contactId
    LEFT JOIN group_metadata ON group_metadata.groupId = conversations.id
    LEFT JOIN conversation_drafts ON conversation_drafts.conversationId = conversations.id
    LEFT JOIN poll_drafts ON poll_drafts.conversationId = conversations.id
    WHERE (
        conversations.type = 'GROUP'
        OR conversations.type = 'DIRECT'
        OR EXISTS (
            SELECT 1
            FROM messages
            WHERE messages.conversationId = conversations.id
        )
    )
      AND NOT EXISTS (
        SELECT 1
        FROM messages
        WHERE messages.conversationId = conversations.id
          AND messages.transportMode = :localDeletionTransportMode
    )
      AND conversations.isVisible = 1
    ORDER BY conversations.updatedAtEpochMilliseconds DESC
    """
    )
    fun observeConversationSummaries(
        localDeletionTransportMode: String,
        localMembershipStartedTransportMode: String,
        contactPhoneNumberChangedTransportMode: String
    ): Flow<List<ConversationSummaryDto>>

    @Query(
        """
        UPDATE conversations
        SET unseenLocalMessageCount = unseenLocalMessageCount + 1
        WHERE id = :conversationId
        """
    )
    suspend fun incrementUnseenLocalMessageCount(conversationId: String): Int

    @Query(
        """
        UPDATE conversations
        SET unseenLocalMessageCount = 0
        WHERE id = :conversationId
        """
    )
    suspend fun clearUnseenLocalMessageCount(conversationId: String): Int

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteConversationMessages(conversationId: String)

    @Transaction
    suspend fun hideGroupConversation(marker: MessageEntity, text: String) {
        deleteConversationMessages(marker.conversationId)
        deleteConversationParticipants(marker.conversationId)
        upsertMessageWithText(marker, text)
        updateConversationTimestamp(
            conversationId = marker.conversationId,
            timestamp = marker.createdAtEpochMilliseconds
        )
    }

    @Query(
        """
        DELETE FROM conversations
        WHERE id = :conversationId
        """
    )
    suspend fun deleteConversation(conversationId: String)

    @Query(
        """
    SELECT *
    FROM messages
    WHERE id = :messageId
    LIMIT 1
    """
    )
    suspend fun findMessageById(messageId: String): MessageEntity?

    @Query(
        """
        SELECT messages.*
        FROM messages
        INNER JOIN conversations
            ON conversations.id = messages.conversationId
        WHERE messages.conversationId = :conversationId
          AND conversations.type = 'GROUP'
          AND messages.isMine = 1
          AND messages.transportMode = 'GROUP_E2EE'
          AND messages.packetId IS NULL
          AND messages.deliveryStatus = 'QUEUED'
          AND NOT EXISTS (
              SELECT 1
              FROM message_recipient_states
              WHERE message_recipient_states.messageId = messages.id
          )
        ORDER BY messages.createdAtEpochMilliseconds, messages.id
        """
    )
    suspend fun findQueuedGroupMessages(conversationId: String): List<MessageEntity>

    /** The groups holding own messages that were never encrypted for anyone yet ([findQueuedGroupMessages]). */
    @Query(
        """
        SELECT DISTINCT messages.conversationId
        FROM messages
        INNER JOIN conversations
            ON conversations.id = messages.conversationId
        WHERE conversations.type = 'GROUP'
          AND messages.isMine = 1
          AND messages.transportMode = 'GROUP_E2EE'
          AND messages.packetId IS NULL
          AND messages.deliveryStatus = 'QUEUED'
          AND NOT EXISTS (
              SELECT 1
              FROM message_recipient_states
              WHERE message_recipient_states.messageId = messages.id
          )
        """
    )
    suspend fun findGroupsWithQueuedMessages(): List<String>

    /** Recipient rows can be committed just before a process crash, with no
     * corresponding outbox row yet. Reconcile that window after activation.
     */
    @Query(
        """
        SELECT DISTINCT messages.*
        FROM messages
        INNER JOIN conversations ON conversations.id = messages.conversationId
        INNER JOIN message_recipient_states AS recipients ON recipients.messageId = messages.id
        WHERE messages.conversationId = :conversationId
          AND conversations.type = 'GROUP'
          AND messages.isMine = 1
          AND messages.transportMode = 'GROUP_E2EE'
          AND recipients.deliveryStatus = 'QUEUED'
        ORDER BY messages.createdAtEpochMilliseconds, messages.id
        """
    )
    suspend fun findGroupMessagesAwaitingOutbox(conversationId: String): List<MessageEntity>

    @Query(
        """
    SELECT
        messages.id AS messageId,
        messages.conversationId AS conversationId,
        COALESCE(messages.senderContactId, conversations.contactId) AS contactId
    FROM messages
    INNER JOIN conversations
        ON conversations.id = messages.conversationId
    WHERE messages.conversationId = :conversationId
      AND messages.isMine = 0
      AND messages.readReceiptSent = 0
      AND messages.contentStatus = 'READABLE'
    ORDER BY messages.createdAtEpochMilliseconds ASC
    """
    )
    suspend fun findMessagesAwaitingReadReceipt(conversationId: String): List<UnreadIncomingMessageDto>

    @Query(
        """
    UPDATE messages
    SET readReceiptSent = 1
    WHERE id = :messageId
      AND isMine = 0
    """
    )
    suspend fun markReadReceiptSent(messageId: String): Int
}
