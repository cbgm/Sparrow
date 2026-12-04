package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeleteConversationDraftUseCaseTest {
    @Test
    fun deletesDraftAndItsAttachmentCopies() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "Hi", null, listOf(picture("plan"), file("offer"))))
            val files = FakeMediaSelectionFileRepository("plan.content", "plan.preview", "offer.content", "other.content")

            DeleteConversationDraftUseCase(drafts, files)("chat").getOrThrow()

            assertNull(drafts.drafts["chat"])
            assertEquals(setOf("other.content"), files.files)
        }

    @Test
    fun discardsEvenWithoutDraftSoAClosingChatCannotSaveOne() =
        runTest {
            val drafts = FakeConversationDraftRepository()

            DeleteConversationDraftUseCase(drafts, FakeMediaSelectionFileRepository())("chat").getOrThrow()

            assertEquals(listOf("chat"), drafts.discarded)
        }
}
