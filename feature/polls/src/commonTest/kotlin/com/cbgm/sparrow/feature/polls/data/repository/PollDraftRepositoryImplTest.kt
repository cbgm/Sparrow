package com.cbgm.sparrow.feature.polls.data.repository

import com.cbgm.sparrow.data.database.dao.PollDraftDao
import com.cbgm.sparrow.data.database.entity.PollDraftEntity
import com.cbgm.sparrow.data.database.entity.PollDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.PollDraftOptionEntity
import com.cbgm.sparrow.feature.polls.data.datasource.PollDraftDataSource
import com.cbgm.sparrow.feature.polls.domain.usecase.picture
import com.cbgm.sparrow.feature.polls.domain.usecase.pollDraft
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PollDraftRepositoryImplTest {
    @Test
    fun savesAndOpensTheSameDraftInOrder() =
        runTest {
            val repository = PollDraftRepositoryImpl(PollDraftDataSource(FakePollDraftDao()))
            val draft = pollDraft(options = listOf("Mountain hut", "", "Pizza"), media = listOf(picture("hut"), picture("pizza", thumbnail = null)))

            repository.save(draft).getOrThrow()

            assertEquals(draft, repository.find("group").getOrThrow()?.copy(updatedAtEpochMilliseconds = 0L))
            assertEquals(setOf("hut.content", "hut.preview", "pizza.content"), repository.findMediaFilePaths().getOrThrow())
        }

    @Test
    fun deletesDraftWithOptionsAndPictures() =
        runTest {
            val dao = FakePollDraftDao()
            val repository = PollDraftRepositoryImpl(PollDraftDataSource(dao))
            repository.save(pollDraft(media = listOf(picture("hut")))).getOrThrow()

            repository.delete("group").getOrThrow()

            assertNull(repository.find("group").getOrThrow())
            assertEquals(emptyList(), dao.findOptions("group"))
            assertEquals(emptyList(), dao.findMedia("group"))
        }

    private class FakePollDraftDao : PollDraftDao {
        private val drafts = mutableMapOf<String, PollDraftEntity>()
        private val options = mutableListOf<PollDraftOptionEntity>()
        private val media = mutableListOf<PollDraftMediaEntity>()

        override suspend fun find(conversationId: String): PollDraftEntity? = drafts[conversationId]

        override suspend fun findOptions(conversationId: String): List<PollDraftOptionEntity> =
            options.filter { it.conversationId == conversationId }.sortedBy { it.position }

        override suspend fun findMedia(conversationId: String): List<PollDraftMediaEntity> =
            media.filter { it.conversationId == conversationId }.sortedBy { it.position }

        override suspend fun findMediaFilePaths(): List<String> =
            media.flatMap { listOfNotNull(it.localFilePath, it.thumbnailFilePath) }.distinct()

        override suspend fun upsertDraft(draft: PollDraftEntity) {
            drafts[draft.conversationId] = draft
        }

        override suspend fun insertOptions(options: List<PollDraftOptionEntity>) {
            this.options += options
        }

        override suspend fun insertMedia(media: List<PollDraftMediaEntity>) {
            this.media += media
        }

        override suspend fun deleteOptions(conversationId: String) {
            options.removeAll { it.conversationId == conversationId }
        }

        override suspend fun deleteMedia(conversationId: String) {
            media.removeAll { it.conversationId == conversationId }
        }

        override suspend fun deleteDraft(conversationId: String) {
            drafts.remove(conversationId)
        }

        override suspend fun deleteOptionsWithoutDraftOrConversation() = Unit

        override suspend fun deleteMediaWithoutDraftOrConversation() = Unit

        override suspend fun deleteDraftsWithoutConversation() = Unit
    }
}
