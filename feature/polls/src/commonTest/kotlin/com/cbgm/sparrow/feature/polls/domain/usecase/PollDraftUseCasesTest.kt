package com.cbgm.sparrow.feature.polls.domain.usecase

import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFileUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.MediaSelectionFileExistsUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PollDraftUseCasesTest {
    @Test
    fun opensDraftAndLeavesOutPicturesWhoseCopyIsGone() =
        runTest {
            val drafts = FakePollDraftRepository(pollDraft(media = listOf(picture("hut"), picture("pizza"))))
            val useCase = GetPollDraftUseCase(drafts, MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository("hut.content", "hut.preview")))

            val restored = useCase("group").getOrThrow()

            assertEquals(listOf(picture("hut")), restored?.draft?.media)
            assertEquals(1, restored?.missingPictureCount)
            assertEquals(listOf(picture("hut")), drafts.drafts.getValue("group").media)
        }

    @Test
    fun aMissingPreviewOnlyDropsThePreview() =
        runTest {
            val useCase =
                GetPollDraftUseCase(FakePollDraftRepository(pollDraft(media = listOf(picture("hut")))), MediaSelectionFileExistsUseCase(FakeMediaSelectionFileRepository("hut.content")))

            val restored = useCase("group").getOrThrow()

            assertEquals(listOf(picture("hut", thumbnail = null)), restored?.draft?.media)
            assertEquals(0, restored?.missingPictureCount)
        }

    @Test
    fun settingsAloneAreNoDraft() =
        runTest {
            val drafts = FakePollDraftRepository(pollDraft())

            SavePollDraftUseCase(drafts)(pollDraft(question = " ", options = listOf("", ""))).getOrThrow()

            assertNull(drafts.drafts["group"])
        }

    @Test
    fun keepsAnOptionAlone() =
        runTest {
            val drafts = FakePollDraftRepository()

            SavePollDraftUseCase(drafts)(pollDraft(question = "", options = listOf("", "Pizza"))).getOrThrow()

            assertEquals(listOf("", "Pizza"), drafts.drafts.getValue("group").options)
        }

    @Test
    fun discardingDeletesTheDraftAndItsPictureCopies() =
        runTest {
            val drafts = FakePollDraftRepository(pollDraft(media = listOf(picture("hut"))))
            val files = FakeMediaSelectionFileRepository("hut.content", "hut.preview", "other.content")

            DeletePollDraftUseCase(drafts, DeleteMediaSelectionFileUseCase(files))("group").getOrThrow()

            assertNull(drafts.drafts["group"])
            assertEquals(setOf("other.content"), files.files)
        }

    @Test
    fun namesTheCopiesKeptAfterDroppingDraftsOfGroupsThatAreGone() =
        runTest {
            val drafts = FakePollDraftRepository(pollDraft(media = listOf(picture("hut"))))

            val kept = FindKeptPollDraftMediaUseCase(drafts)().getOrThrow()

            assertTrue(drafts.deletedWithoutGroup)
            assertEquals(setOf("hut.content", "hut.preview"), kept)
        }
}
