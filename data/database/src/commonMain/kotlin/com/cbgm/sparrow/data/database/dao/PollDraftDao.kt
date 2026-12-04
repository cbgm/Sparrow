package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.PollDraftEntity
import com.cbgm.sparrow.data.database.entity.PollDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.PollDraftOptionEntity

@Dao
interface PollDraftDao {
    @Query("SELECT * FROM poll_drafts WHERE conversationId = :conversationId LIMIT 1")
    suspend fun find(conversationId: String): PollDraftEntity?

    @Query("SELECT * FROM poll_draft_options WHERE conversationId = :conversationId ORDER BY position ASC")
    suspend fun findOptions(conversationId: String): List<PollDraftOptionEntity>

    @Query("SELECT * FROM poll_draft_media WHERE conversationId = :conversationId ORDER BY position ASC")
    suspend fun findMedia(conversationId: String): List<PollDraftMediaEntity>

    @Query(
        """
        SELECT localFilePath FROM poll_draft_media
        UNION
        SELECT thumbnailFilePath FROM poll_draft_media WHERE thumbnailFilePath IS NOT NULL
        """
    )
    suspend fun findMediaFilePaths(): List<String>

    @Transaction
    suspend fun replace(draft: PollDraftEntity, options: List<PollDraftOptionEntity>, media: List<PollDraftMediaEntity>) {
        upsertDraft(draft)
        deleteOptions(draft.conversationId)
        deleteMedia(draft.conversationId)
        insertOptions(options)
        insertMedia(media)
    }

    @Transaction
    suspend fun delete(conversationId: String) {
        deleteOptions(conversationId)
        deleteMedia(conversationId)
        deleteDraft(conversationId)
    }

    /** Drafts of groups that no longer exist. */
    @Transaction
    suspend fun deleteWithoutConversation() {
        deleteOptionsWithoutDraftOrConversation()
        deleteMediaWithoutDraftOrConversation()
        deleteDraftsWithoutConversation()
    }

    @Upsert
    suspend fun upsertDraft(draft: PollDraftEntity)

    @Insert
    suspend fun insertOptions(options: List<PollDraftOptionEntity>)

    @Insert
    suspend fun insertMedia(media: List<PollDraftMediaEntity>)

    @Query("DELETE FROM poll_draft_options WHERE conversationId = :conversationId")
    suspend fun deleteOptions(conversationId: String)

    @Query("DELETE FROM poll_draft_media WHERE conversationId = :conversationId")
    suspend fun deleteMedia(conversationId: String)

    @Query("DELETE FROM poll_drafts WHERE conversationId = :conversationId")
    suspend fun deleteDraft(conversationId: String)

    @Query(
        """
        DELETE FROM poll_draft_options
        WHERE conversationId NOT IN (SELECT conversationId FROM poll_drafts)
           OR conversationId NOT IN (SELECT id FROM conversations)
        """
    )
    suspend fun deleteOptionsWithoutDraftOrConversation()

    @Query(
        """
        DELETE FROM poll_draft_media
        WHERE conversationId NOT IN (SELECT conversationId FROM poll_drafts)
           OR conversationId NOT IN (SELECT id FROM conversations)
        """
    )
    suspend fun deleteMediaWithoutDraftOrConversation()

    @Query("DELETE FROM poll_drafts WHERE conversationId NOT IN (SELECT id FROM conversations)")
    suspend fun deleteDraftsWithoutConversation()
}
