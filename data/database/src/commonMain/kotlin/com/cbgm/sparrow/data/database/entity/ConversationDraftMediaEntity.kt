package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity
import androidx.room.Index

/** An attachment of a [ConversationDraftEntity]: the private copy Sparrow made when it was attached. */
@Entity(
    tableName = "conversation_draft_media",
    primaryKeys = ["conversationId", "mediaId"],
    indices = [Index(value = ["conversationId", "position"])]
)
data class ConversationDraftMediaEntity(
    val conversationId: String,
    val mediaId: String,
    val position: Int,
    /** [ConversationDraftMediaKind] name. */
    val kind: String,
    val localFilePath: String,
    val thumbnailFilePath: String?,
    val byteSize: Long,
    val mimeType: String,
    val source: String,
    val sourceReference: String?,
    val fileName: String?,
    val width: Int?,
    val height: Int?,
    val durationMilliseconds: Long?
)

enum class ConversationDraftMediaKind {
    IMAGE,
    VIDEO,
    FILE
}
