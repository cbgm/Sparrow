package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeleteUnusedComposerMediaUseCaseTest {
    @Test
    fun keepsTheCopiesDraftsUse() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "", null, listOf(picture("plan"))))
            val files = FakeMediaSelectionFileRepository("plan.content", "plan.preview", "left.content")

            DeleteUnusedComposerMediaUseCase(drafts, files)().getOrThrow()

            assertTrue(drafts.deletedWithoutConversation)
            assertEquals(setOf("plan.content", "plan.preview"), files.keptByStaleCleanup)
        }
}
