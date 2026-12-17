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
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation

/**
 * The chat list: the notes chat always comes first, also before it has any notes ([notesName] is its name in the
 * user's language), then the other chats as they are ordered.
 */
internal fun List<ConversationOverview>.toOverviewUiState(
    notesName: String,
    activeAutoReplyName: String?,
    waitingForRoute: Boolean = false,
    error: String? = null
): OverviewUiState =
    OverviewUiState(
        conversations = toChatList(notesName),
        activeAutoReplyName = activeAutoReplyName,
        waitingForRoute = waitingForRoute,
        isLoading = false,
        error = error
    )

internal fun List<ConversationOverview>.toChatList(notesName: String): List<ConversationListItemUi> {
    val notes =
        firstOrNull { conversation -> conversation.type == ConversationOverviewType.NOTES }
            ?.copy(displayName = notesName)
            ?.toConversationListItem()
            ?: ConversationListItemUi(
                conversationId = NotesConversation.ID,
                contactId = "",
                contactName = notesName,
                avatarTarget = null,
                timestamp = "",
                isNotes = true
            )
    return listOf(notes) + filterNot { it.type == ConversationOverviewType.NOTES }.map(ConversationOverview::toConversationListItem)
}

internal fun ConversationOverview.toConversationListItem(): ConversationListItemUi =
    ConversationListItemUi(
        conversationId = id,
        contactId = contactId,
        contactName = displayName,
        avatarTarget =
            when (type) {
                ConversationOverviewType.DIRECT -> AvatarTarget.User(contactId)
                ConversationOverviewType.GROUP -> AvatarTarget.Group(id)
                ConversationOverviewType.NOTES -> null
            },
        lastMessage = lastMessageText.orEmpty(),
        hasMessages = lastMessageTimestamp != null,
        timestamp = lastMessageTimestamp?.let(::formatMessageTimestamp).orEmpty(),
        unreadCount = unreadCount,
        isGroup = type == ConversationOverviewType.GROUP,
        isNotes = type == ConversationOverviewType.NOTES,
        avatarRing =
            when {
                type != ConversationOverviewType.DIRECT -> AvatarRing.NONE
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
