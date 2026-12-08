package com.cbgm.sparrow.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A poll being created in a group and not sent yet. One row per group; its options are in [PollDraftOptionEntity],
 * its pictures in [PollDraftMediaEntity]. Drafts of groups that are gone are removed at startup.
 */
@Entity(tableName = "poll_drafts")
data class PollDraftEntity(
    @PrimaryKey
    val conversationId: String,
    val question: String,
    val description: String,
    val expiryEnabled: Boolean,
    val expiryMinutes: String,
    val allowMultipleSelection: Boolean,
    val allowVoteChange: Boolean,
    val isAnonymous: Boolean,
    val updatedAtEpochMilliseconds: Long
)
