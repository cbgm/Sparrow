package com.cbgm.sparrow.feature.chats.domain.model.draft

import com.cbgm.sparrow.feature.media.domain.model.MediaSelection

/** What was typed in a conversation and not sent yet; it survives closing the chat and the app. */
data class ConversationDraft(
    val conversationId: String,
    val text: String,
    val replyToMessageId: String?,
    val media: List<MediaSelection>
) {
    /** A reply alone is no draft: without text or attachments there is nothing to keep. */
    val isEmpty: Boolean get() = text.isBlank() && media.isEmpty()
}

/** A draft as it is opened again: attachments whose copy is gone are left out and counted. */
data class RestoredConversationDraft(
    val draft: ConversationDraft,
    val missingAttachmentCount: Int
)
