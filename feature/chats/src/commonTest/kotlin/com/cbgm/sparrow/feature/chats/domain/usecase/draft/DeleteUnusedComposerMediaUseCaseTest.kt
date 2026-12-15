package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteStaleMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.FindKeptPollDraftMediaUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeleteUnusedComposerMediaUseCaseTest {
    @Test
    fun keepsTheCopiesDraftsUse() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "", null, listOf(picture("plan"))))
            val pollDrafts = FakePollDraftRepository(pollDraft("group", listOf(picture("hut", thumbnail = null))))
            val files = FakeMediaSelectionFileRepository("plan.content", "plan.preview", "hut.content", "left.content")

            DeleteUnusedComposerMediaUseCase(drafts, DeleteStaleMediaSelectionFilesUseCase(files), FindKeptPollDraftMediaUseCase(pollDrafts))().getOrThrow()

            assertTrue(drafts.deletedWithoutConversation)
            assertEquals(setOf("plan.content", "plan.preview", "hut.content"), files.keptByStaleCleanup)
        }
}
