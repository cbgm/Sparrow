package com.cbgm.sparrow.feature.chats.domain.repository.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft

interface ConversationDraftRepository {
    suspend fun find(conversationId: String): Result<ConversationDraft?>

    suspend fun save(draft: ConversationDraft): Result<Unit>

    suspend fun delete(conversationId: String): Result<Unit>

    /**
     * Removes the draft of a chat that was deleted or left. A chat screen still closing cannot save it again; saving
     * works once the chat is opened again ([find]).
     */
    suspend fun discard(conversationId: String): Result<Unit>

    /** Removes the drafts of conversations that no longer exist. */
    suspend fun deleteWithoutConversation(): Result<Unit>

    /** The private copies all drafts still use. */
    suspend fun findMediaFilePaths(): Result<Set<String>>
}
