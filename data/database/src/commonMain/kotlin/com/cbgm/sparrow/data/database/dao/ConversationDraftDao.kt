package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.ConversationDraftEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaEntity

@Dao
interface ConversationDraftDao {
    @Query("SELECT * FROM conversation_drafts WHERE conversationId = :conversationId LIMIT 1")
    suspend fun find(conversationId: String): ConversationDraftEntity?

    @Query("SELECT * FROM conversation_draft_media WHERE conversationId = :conversationId ORDER BY position ASC")
    suspend fun findMedia(conversationId: String): List<ConversationDraftMediaEntity>

    @Query(
        """
        SELECT localFilePath FROM conversation_draft_media
        UNION
        SELECT thumbnailFilePath FROM conversation_draft_media WHERE thumbnailFilePath IS NOT NULL
        """
    )
    suspend fun findMediaFilePaths(): List<String>

    @Transaction
    suspend fun replace(draft: ConversationDraftEntity, media: List<ConversationDraftMediaEntity>) {
        upsertDraft(draft)
        deleteMedia(draft.conversationId)
        insertMedia(media)
    }

    @Transaction
    suspend fun delete(conversationId: String) {
        deleteMedia(conversationId)
        deleteDraft(conversationId)
    }

    /** Drafts of conversations that no longer exist (a removed contact takes its conversation along). */
    @Transaction
    suspend fun deleteWithoutConversation() {
        deleteMediaWithoutDraftOrConversation()
        deleteDraftsWithoutConversation()
    }

    @Upsert
    suspend fun upsertDraft(draft: ConversationDraftEntity)

    @Insert
    suspend fun insertMedia(media: List<ConversationDraftMediaEntity>)

    @Query("DELETE FROM conversation_draft_media WHERE conversationId = :conversationId")
    suspend fun deleteMedia(conversationId: String)

    @Query("DELETE FROM conversation_drafts WHERE conversationId = :conversationId")
    suspend fun deleteDraft(conversationId: String)

    @Query(
        """
        DELETE FROM conversation_draft_media
        WHERE conversationId NOT IN (SELECT conversationId FROM conversation_drafts)
           OR conversationId NOT IN (SELECT id FROM conversations)
        """
    )
    suspend fun deleteMediaWithoutDraftOrConversation()

    @Query("DELETE FROM conversation_drafts WHERE conversationId NOT IN (SELECT id FROM conversations)")
    suspend fun deleteDraftsWithoutConversation()
}
