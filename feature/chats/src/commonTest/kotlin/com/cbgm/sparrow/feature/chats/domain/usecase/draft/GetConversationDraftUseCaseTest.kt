package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.media.domain.usecase.MediaSelectionFileExistsUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GetConversationDraftUseCaseTest {
    @Test
    fun opensDraftWithAllAttachments() =
        runTest {
            val draft = ConversationDraft("chat", "Here is the offer", "message-1", listOf(file("offer"), picture("plan")))
            val useCase =
                GetConversationDraftUseCase(
                    FakeConversationDraftRepository(draft),
                    MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository("offer.content", "plan.content", "plan.preview"))
                )

            val restored = useCase("chat").getOrThrow()

            assertEquals(draft, restored?.draft)
            assertEquals(0, restored?.missingAttachmentCount)
        }

    @Test
    fun leavesOutAttachmentWhoseCopyIsGoneAndKeepsThatForGood() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "Here is the offer", null, listOf(file("offer"), picture("plan"))))
            val useCase = GetConversationDraftUseCase(drafts, MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository("offer.content")))

            val restored = useCase("chat").getOrThrow()

            assertEquals(listOf(file("offer")), restored?.draft?.media)
            assertEquals(1, restored?.missingAttachmentCount)
            assertEquals(listOf(file("offer")), drafts.drafts.getValue("chat").media)
        }

    @Test
    fun dropsOnlyAMissingPreview() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "", null, listOf(picture("plan"))))
            val useCase = GetConversationDraftUseCase(drafts, MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository("plan.content")))

            val restored = useCase("chat").getOrThrow()

            assertEquals(listOf(picture("plan", thumbnail = null)), restored?.draft?.media)
            assertEquals(0, restored?.missingAttachmentCount)
        }

    @Test
    fun removesDraftThatHadOnlyMissingAttachments() =
        runTest {
            val drafts = FakeConversationDraftRepository(ConversationDraft("chat", "", null, listOf(file("offer"))))
            val useCase = GetConversationDraftUseCase(drafts, MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository()))

            val restored = useCase("chat").getOrThrow()

            assertEquals(1, restored?.missingAttachmentCount)
            assertNull(drafts.drafts["chat"])
        }

    @Test
    fun hasNothingWithoutDraft() =
        runTest {
            val useCase = GetConversationDraftUseCase(FakeConversationDraftRepository(), MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository()))

            assertNull(useCase("chat").getOrThrow())
        }
}
