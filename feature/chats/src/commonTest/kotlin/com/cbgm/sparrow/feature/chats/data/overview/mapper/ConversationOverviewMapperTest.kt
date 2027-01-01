package com.cbgm.sparrow.feature.chats.data.overview.mapper

import com.cbgm.sparrow.data.database.entity.ConversationType
import com.cbgm.sparrow.data.database.model.ConversationSummaryDto
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewDraft
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewDraftAttachment
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConversationOverviewMapperTest {
    @Test
    fun identifiesLatestMessageAttachments() {
        val cases = mapOf(
            MessageAttachmentType.IMAGE to ConversationOverviewPreview.MEDIA,
            MessageAttachmentType.VIDEO to ConversationOverviewPreview.MEDIA,
            MessageAttachmentType.FILE to ConversationOverviewPreview.MEDIA,
            MessageAttachmentType.LOCATION to ConversationOverviewPreview.LOCATION,
            MessageAttachmentType.CONTACT to ConversationOverviewPreview.CONTACT_CARD,
            MessageAttachmentType.VOICE to ConversationOverviewPreview.VOICE,
            MessageAttachmentType.POLL to ConversationOverviewPreview.POLL
        )
        cases.forEach { (type, expected) ->
            assertEquals(expected, summary(type).toConversationOverview().lastMessagePreview)
        }
        assertEquals(null, summary(null).toConversationOverview().lastMessagePreview)
    }

    @Test
    fun mapsDraftWithItsFirstAttachment() {
        val draft =
            summary(null).copy(draftText = "Here is the offer", draftMediaCount = 2, draftFirstMediaKind = "FILE")
                .toConversationOverview().draft
        assertEquals(ConversationOverviewDraft("Here is the offer", 2, ConversationOverviewDraftAttachment.FILE), draft)
    }

    @Test
    fun hasNoDraftWithoutDraftRow() {
        assertNull(summary(null).toConversationOverview().draft)
        assertNull(summary(null).toConversationOverview().pollDraftQuestion)
    }

    @Test
    fun mapsPollDraftQuestion() {
        assertEquals("Where?", summary(null).copy(pollDraftQuestion = "Where?").toConversationOverview().pollDraftQuestion)
    }

    @Test
    fun keepsDraftOfUnknownAttachmentKindWithoutKind() {
        val draft = summary(null).copy(draftText = "", draftMediaCount = 1, draftFirstMediaKind = "LATER").toConversationOverview().draft
        assertEquals(ConversationOverviewDraft("", 1, null), draft)
    }

    private fun summary(attachmentType: MessageAttachmentType?) = ConversationSummaryDto(
        conversationId = "conversation",
        contactId = "contact",
        contactName = "Contact",
        conversationType = ConversationType.DIRECT.name,
        conversationTitle = null,
        participantCount = 2,
        lastMessageText = "",
        unreadCount = 0,
        lastMessageTimestamp = 12L,
        updatedAtEpochMilliseconds = 12L,
        lastMessageAttachmentType = attachmentType?.name
    )
}
