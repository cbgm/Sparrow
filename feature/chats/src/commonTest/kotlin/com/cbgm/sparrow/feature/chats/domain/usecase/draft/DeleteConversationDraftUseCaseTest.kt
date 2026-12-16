package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFileUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.DeletePollDraftUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeleteConversationDraftUseCaseTest {
    @Test
    fun deletesDraftAndItsAttachmentCopies() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "Hi", null, listOf(picture("plan"), file("offer"))))
            val pollDrafts = FakePollDraftRepository(pollDraft("chat", listOf(picture("hut"))))
            val files = FakeMediaSelectionFileRepository("plan.content", "plan.preview", "offer.content", "hut.content", "hut.preview", "other.content")

            DeleteConversationDraftUseCase(drafts, DeleteMediaSelectionFileUseCase(files), DeletePollDraftUseCase(pollDrafts, DeleteMediaSelectionFileUseCase(files)))("chat").getOrThrow()

            assertNull(drafts.drafts["chat"])
            assertNull(pollDrafts.drafts["chat"])
            assertEquals(setOf("other.content"), files.files)
        }

    @Test
    fun discardsEvenWithoutDraftSoAClosingChatCannotSaveOne() =
        runTest {
            val drafts = FakeConversationDraftRepository()

            val files = FakeMediaSelectionFileRepository()

            DeleteConversationDraftUseCase(drafts, DeleteMediaSelectionFileUseCase(files), DeletePollDraftUseCase(FakePollDraftRepository(), DeleteMediaSelectionFileUseCase(files)))("chat").getOrThrow()

            assertEquals(listOf("chat"), drafts.discarded)
        }
}
