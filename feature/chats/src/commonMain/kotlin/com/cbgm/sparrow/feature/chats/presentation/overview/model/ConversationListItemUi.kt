package com.cbgm.sparrow.feature.chats.presentation.overview.model

import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.avatar.presentation.model.AvatarRing

data class ConversationListItemUi(
    val conversationId: String,
    val contactId: String,
    val contactName: String,
    /** Null for the notes chat, which shows a bookmark instead of a picture. */
    val avatarTarget: AvatarTarget?,
    val lastMessage: String = "",
    val hasMessages: Boolean = false,
    val timestamp: String,
    val unreadCount: Int = 0,
    val isGroup: Boolean = false,
    /** The chat with yourself: always first, cannot be deleted. */
    val isNotes: Boolean = false,
    val lastMessagePreview: LastMessagePreviewUi? = null,
    val avatarRing: AvatarRing = AvatarRing.NONE,
    val draft: DraftPreviewUi? = null,
    val pollDraftQuestion: String? = null
)

data class DraftPreviewUi(
    val text: String,
    val attachmentCount: Int,
    val firstAttachment: DraftAttachmentUi?
)

enum class DraftAttachmentUi {
    PICTURE,
    VIDEO,
    FILE
}

enum class LastMessagePreviewUi {
    MEDIA,
    LOCATION,
    CONTACT_CARD,
    VOICE,
    POLL,
    ATTACHMENT,
    EXPENSE
}
