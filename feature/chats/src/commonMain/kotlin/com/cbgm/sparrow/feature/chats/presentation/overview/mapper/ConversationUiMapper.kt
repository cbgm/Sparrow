package com.cbgm.sparrow.feature.chats.presentation.overview.mapper

import com.cbgm.sparrow.core.util.time.formatMessageTimestamp
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.avatar.presentation.model.AvatarRing
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverview
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewDraft
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewDraftAttachment
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewPreview
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewType
import com.cbgm.sparrow.feature.chats.presentation.overview.model.ConversationListItemUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.DraftAttachmentUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.DraftPreviewUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.LastMessagePreviewUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.OverviewUiState

internal fun List<ConversationOverview>.toOverviewUiState(
    activeAutoReplyName: String?,
    waitingForRoute: Boolean = false,
    error: String? = null
): OverviewUiState =
    OverviewUiState(
        conversations = map(ConversationOverview::toConversationListItem),
        activeAutoReplyName = activeAutoReplyName,
        waitingForRoute = waitingForRoute,
        isLoading = false,
        error = error
    )

internal fun ConversationOverview.toConversationListItem(): ConversationListItemUi =
    ConversationListItemUi(
        conversationId = id,
        contactId = contactId,
        contactName = displayName,
        avatarTarget =
            when (type) {
                ConversationOverviewType.DIRECT -> AvatarTarget.User(contactId)
                ConversationOverviewType.GROUP -> AvatarTarget.Group(id)
            },
        lastMessage = lastMessageText.orEmpty(),
        hasMessages = lastMessageTimestamp != null,
        timestamp = lastMessageTimestamp?.let(::formatMessageTimestamp).orEmpty(),
        unreadCount = unreadCount,
        isGroup = type == ConversationOverviewType.GROUP,
        avatarRing =
            when {
                type == ConversationOverviewType.GROUP -> AvatarRing.NONE
                isMutuallyVerified -> AvatarRing.VERIFIED
                else -> AvatarRing.PENDING
            },
        lastMessagePreview =
            when (lastMessagePreview) {
                ConversationOverviewPreview.MEDIA -> LastMessagePreviewUi.MEDIA
                ConversationOverviewPreview.LOCATION -> LastMessagePreviewUi.LOCATION
                ConversationOverviewPreview.CONTACT_CARD -> LastMessagePreviewUi.CONTACT_CARD
                ConversationOverviewPreview.VOICE -> LastMessagePreviewUi.VOICE
                ConversationOverviewPreview.POLL -> LastMessagePreviewUi.POLL
                ConversationOverviewPreview.ATTACHMENT -> LastMessagePreviewUi.ATTACHMENT
                ConversationOverviewPreview.EXPENSE -> LastMessagePreviewUi.EXPENSE
                null -> null
            },
        draft = draft?.toDraftPreview(),
        pollDraftQuestion = pollDraftQuestion
    )

private fun ConversationOverviewDraft.toDraftPreview(): DraftPreviewUi =
    DraftPreviewUi(
        text = text,
        attachmentCount = attachmentCount,
        firstAttachment =
            when (firstAttachment) {
                ConversationOverviewDraftAttachment.PICTURE -> DraftAttachmentUi.PICTURE
                ConversationOverviewDraftAttachment.VIDEO -> DraftAttachmentUi.VIDEO
                ConversationOverviewDraftAttachment.FILE -> DraftAttachmentUi.FILE
                null -> null
            }
    )
