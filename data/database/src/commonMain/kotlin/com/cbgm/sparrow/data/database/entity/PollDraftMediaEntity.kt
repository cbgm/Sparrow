package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity
import androidx.room.Index

/** A picture of a [PollDraftEntity]: the private copy Sparrow made when it was added. */
@Entity(
    tableName = "poll_draft_media",
    primaryKeys = ["conversationId", "mediaId"],
    indices = [Index(value = ["conversationId", "position"])]
)
data class PollDraftMediaEntity(
    val conversationId: String,
    val mediaId: String,
    val position: Int,
    val localFilePath: String,
    val thumbnailFilePath: String?,
    val byteSize: Long,
    val mimeType: String,
    val source: String,
    val sourceReference: String?,
    val width: Int?,
    val height: Int?
)
