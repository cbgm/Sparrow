package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * What was typed in a conversation and not sent yet. One row per conversation; its attachments are in
 * [ConversationDraftMediaEntity]. Drafts of conversations that are gone are removed at startup.
 */
@Entity(tableName = "conversation_drafts")
data class ConversationDraftEntity(
    @PrimaryKey
    val conversationId: String,
    val text: String,
    val replyToMessageId: String?,
    val updatedAtEpochMilliseconds: Long
)
