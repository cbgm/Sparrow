package com.cbgm.sparrow.data.database.model

import com.cbgm.sparrow.protocol.attachment.MessageAttachmentType

data class ConversationSummaryDto(
    val conversationId: String,
    val contactId: String?,
    val contactName: String?,
    val conversationType: String,
    val conversationTitle: String?,
    val participantCount: Int,
    val lastMessageText: String?,
    val unreadCount: Int,
    val lastMessageTimestamp: Long?,
    val updatedAtEpochMilliseconds: Long,
    val lastMessageAttachmentType: MessageAttachmentType? = null,
    /** Both sides verified each other's identity keys; always false for groups. */
    val isMutuallyVerified: Boolean = false,
    /** Null without a draft; the draft's text otherwise (empty when it has only attachments). */
    val draftText: String? = null,
    val draftMediaCount: Int = 0,
    /** [com.cbgm.sparrow.data.database.entity.ConversationDraftMediaKind] name of the first attachment. */
    val draftFirstMediaKind: String? = null,
    /** Null without a poll draft; its question otherwise (empty while none is typed). */
    val pollDraftQuestion: String? = null
)
