package com.cbgm.sparrow.feature.chats.data.draft.repository

import com.cbgm.sparrow.data.database.dao.ConversationDraftDao
import com.cbgm.sparrow.data.database.entity.ConversationDraftEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaEntity
import com.cbgm.sparrow.feature.chats.data.draft.datasource.ConversationDraftDataSource
import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.media.domain.model.FileMediaSelection
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaSource
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConversationDraftRepositoryImplTest {
    private val draft =
        ConversationDraft(
            conversationId = "chat",
            text = "Here is the offer",
            replyToMessageId = "message-1",
            media =
                listOf(
                    FileMediaSelection("offer", "offer.content", 10L, "application/pdf", fileName = "offer.pdf"),
                    VisualMediaSelection(
                        id = "plan",
                        localFilePath = "plan.content",
                        byteSize = 20L,
                        mimeType = "video/mp4",
                        source = MediaSource.CAMERA,
                        type = MediaContentType.VIDEO,
                        thumbnailFilePath = "plan.preview",
                        width = 2,
                        height = 3,
                        durationMilliseconds = 4L
                    )
                )
        )

    @Test
    fun savesAndOpensTheSameDraftInOrder() =
        runTest {
            val repository = ConversationDraftRepositoryImpl(ConversationDraftDataSource(FakeConversationDraftDao()))

            repository.save(draft).getOrThrow()

            assertEquals(draft, repository.find("chat").getOrThrow())
            assertEquals(setOf("offer.content", "plan.content", "plan.preview"), repository.findMediaFilePaths().getOrThrow())
        }

    @Test
    fun aDiscardedChatSavesNothingUntilItIsOpenedAgain() =
        runTest {
            val repository = ConversationDraftRepositoryImpl(ConversationDraftDataSource(FakeConversationDraftDao()))
            repository.save(draft).getOrThrow()

            repository.discard("chat").getOrThrow()
            repository.save(draft).getOrThrow()
            assertNull(repository.find("chat").getOrThrow())

            repository.save(draft).getOrThrow()
            assertEquals(draft, repository.find("chat").getOrThrow())
        }

    private class FakeConversationDraftDao : ConversationDraftDao {
        private val drafts = mutableMapOf<String, ConversationDraftEntity>()
        private val media = mutableListOf<ConversationDraftMediaEntity>()

        override suspend fun find(conversationId: String): ConversationDraftEntity? = drafts[conversationId]

        override suspend fun findMedia(conversationId: String): List<ConversationDraftMediaEntity> =
            media.filter { it.conversationId == conversationId }.sortedBy { it.position }

        override suspend fun findMediaFilePaths(): List<String> =
            media.flatMap { listOfNotNull(it.localFilePath, it.thumbnailFilePath) }.distinct()

        override suspend fun upsertDraft(draft: ConversationDraftEntity) {
            drafts[draft.conversationId] = draft
        }

        override suspend fun insertMedia(media: List<ConversationDraftMediaEntity>) {
            this.media += media
        }

        override suspend fun deleteMedia(conversationId: String) {
            media.removeAll { it.conversationId == conversationId }
        }

        override suspend fun deleteDraft(conversationId: String) {
            drafts.remove(conversationId)
        }

        override suspend fun deleteMediaWithoutDraftOrConversation() = Unit

        override suspend fun deleteDraftsWithoutConversation() = Unit
    }
}
