package com.cbgm.sparrow.feature.chats.domain.repository.direct

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.chats.domain.model.MessageHistoryCursor
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectConversation
import com.cbgm.sparrow.feature.chats.domain.model.notes.NotesChat
import kotlinx.coroutines.flow.Flow

interface DirectConversationReadRepository {
    /** [attachmentParts] loads the attachment parts of the visible messages; attachments owns them. */
    fun observe(
        conversationId: String,
        attachmentParts: (messageIds: List<String>) -> Flow<Map<String, List<MessagePart>>>,
        oldestCursor: MessageHistoryCursor? = null
    ): Flow<DirectConversation?>

    /** The notes chat (messages to yourself); null until it exists. */
    fun observeNotes(
        attachmentParts: (messageIds: List<String>) -> Flow<Map<String, List<MessagePart>>>,
        oldestCursor: MessageHistoryCursor? = null
    ): Flow<NotesChat?>

    suspend fun findContactId(conversationId: String): Result<String?>

    suspend fun findConversationId(contactId: String): Result<String?>
}
