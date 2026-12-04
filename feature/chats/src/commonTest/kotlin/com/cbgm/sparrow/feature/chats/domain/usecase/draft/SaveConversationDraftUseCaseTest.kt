package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SaveConversationDraftUseCaseTest {
    @Test
    fun keepsTextAndAttachments() =
        runTest {
            val drafts = FakeConversationDraftRepository()
            val draft = ConversationDraft("chat", "Hi", "message-1", listOf(file("offer")))

            SaveConversationDraftUseCase(drafts)(draft).getOrThrow()

            assertEquals(draft, drafts.drafts["chat"])
        }

    @Test
    fun emptyComposerRemovesTheDraftEvenWithAReply() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "Hi", null, emptyList()))

            SaveConversationDraftUseCase(drafts)(ConversationDraft("chat", "  ", "message-1", emptyList())).getOrThrow()

            assertNull(drafts.drafts["chat"])
        }
}
