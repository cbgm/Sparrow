package com.cbgm.sparrow.feature.chats.data.overview.mapper

import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaKind
import com.cbgm.sparrow.data.database.entity.ConversationType
import com.cbgm.sparrow.data.database.model.ConversationSummaryDto
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverview
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewDraft
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewDraftAttachment
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewPreview
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewType

internal fun ConversationSummaryDto.toConversationOverview(): ConversationOverview {
    val type =
        when (conversationType) {
            ConversationType.GROUP.name -> ConversationOverviewType.GROUP
            ConversationType.NOTES.name -> ConversationOverviewType.NOTES
            else -> ConversationOverviewType.DIRECT
        }
    // The notes chat gets its name in the user's language from the screen.
    val displayName =
        when (type) {
            ConversationOverviewType.GROUP -> conversationTitle.orEmpty()
            ConversationOverviewType.NOTES -> ""
            ConversationOverviewType.DIRECT -> contactName.orEmpty()
        }

    return ConversationOverview(
        id = conversationId,
        contactId = contactId.orEmpty(),
        displayName = displayName,
        lastMessageText = lastMessageText,
        lastMessageTimestamp = lastMessageTimestamp,
        updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
        unreadCount = unreadCount,
        participantCount = participantCount,
        type = type,
        isMutuallyVerified = isMutuallyVerified,
        draft = toConversationOverviewDraft(),
        pollDraftQuestion = pollDraftQuestion,
        lastMessagePreview =
            when (MessageAttachmentType.entries.firstOrNull { type -> type.name == lastMessageAttachmentType }) {
                null -> null
                MessageAttachmentType.IMAGE,
                MessageAttachmentType.VIDEO,
                MessageAttachmentType.FILE -> ConversationOverviewPreview.MEDIA
                MessageAttachmentType.LOCATION -> ConversationOverviewPreview.LOCATION
                MessageAttachmentType.CONTACT -> ConversationOverviewPreview.CONTACT_CARD
                MessageAttachmentType.VOICE -> ConversationOverviewPreview.VOICE
                MessageAttachmentType.POLL -> ConversationOverviewPreview.POLL
                MessageAttachmentType.PAYMENT_TRANSFER,
                MessageAttachmentType.EXPENSE_BOARD,
                MessageAttachmentType.EXPENSE_BOARD_CLOSED,
                MessageAttachmentType.EXPENSE -> ConversationOverviewPreview.EXPENSE
            }
    )
}

private fun ConversationSummaryDto.toConversationOverviewDraft(): ConversationOverviewDraft? =
    draftText?.let { text ->
        ConversationOverviewDraft(
            text = text,
            attachmentCount = draftMediaCount,
            firstAttachment =
                when (ConversationDraftMediaKind.entries.firstOrNull { it.name == draftFirstMediaKind }) {
                    ConversationDraftMediaKind.IMAGE -> ConversationOverviewDraftAttachment.PICTURE
                    ConversationDraftMediaKind.VIDEO -> ConversationOverviewDraftAttachment.VIDEO
                    ConversationDraftMediaKind.FILE -> ConversationOverviewDraftAttachment.FILE
                    null -> null
                }
        )
    }
