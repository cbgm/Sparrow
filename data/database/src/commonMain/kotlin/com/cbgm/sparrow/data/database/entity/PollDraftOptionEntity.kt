package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity

/** An answer option of a [PollDraftEntity], in order; empty options are kept as typed. */
@Entity(
    tableName = "poll_draft_options",
    primaryKeys = ["conversationId", "position"]
)
data class PollDraftOptionEntity(
    val conversationId: String,
    val position: Int,
    val text: String
)
