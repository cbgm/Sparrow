package com.cbgm.sparrow.feature.chats.domain.model.overview

data class ConversationOverview(
    val id: String,
    val contactId: String,
    val displayName: String,
    val lastMessageText: String?,
    val lastMessageTimestamp: Long?,
    val updatedAtEpochMilliseconds: Long,
    val unreadCount: Int,
    val participantCount: Int,
    val type: ConversationOverviewType,
    val lastMessagePreview: ConversationOverviewPreview? = null,
    val isMutuallyVerified: Boolean = false,
    /** What was typed and not sent yet; shown instead of the last message, the chat keeps its place. */
    val draft: ConversationOverviewDraft? = null,
    /** The question of a poll being created and not sent yet; empty while none is typed. Shown when there is no draft. */
    val pollDraftQuestion: String? = null
)

data class ConversationOverviewDraft(
    val text: String,
    val attachmentCount: Int,
    val firstAttachment: ConversationOverviewDraftAttachment?
)

enum class ConversationOverviewDraftAttachment {
    PICTURE,
    VIDEO,
    FILE
}

enum class ConversationOverviewType {
    DIRECT,
    GROUP,

    /** The chat with yourself, kept only on this phone. */
    NOTES
}

/** The kind of attachment on the latest message, not on an earlier message. */
enum class ConversationOverviewPreview {
    MEDIA,
    LOCATION,
    CONTACT_CARD,
    VOICE,
    POLL,
    ATTACHMENT,
    EXPENSE
}
