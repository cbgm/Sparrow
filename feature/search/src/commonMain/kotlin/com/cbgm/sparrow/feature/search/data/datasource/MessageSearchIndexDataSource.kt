package com.cbgm.sparrow.feature.search.data.datasource

import com.cbgm.sparrow.data.database.dao.MessageSearchDao
import com.cbgm.sparrow.data.database.entity.MessageSearchEmbeddingEntity
import com.cbgm.sparrow.feature.search.data.mapper.EmbeddingCodecMapper
import com.cbgm.sparrow.feature.search.data.mapper.toEmbeddingText
import com.cbgm.sparrow.feature.search.domain.model.MessageToIndex
import com.cbgm.sparrow.feature.search.domain.model.SemanticSearchIndexProgress

internal class MessageSearchIndexDataSource(
    private val dao: MessageSearchDao
) {
    suspend fun deleteOutdated() {
        dao.deleteEmbeddingsForOtherModels(SEMANTIC_SEARCH_INDEX_VERSION)
    }

    suspend fun progress(): SemanticSearchIndexProgress {
        val total = dao.getSearchableMessageCount()
        val processed = dao.getIndexedMessageCount(SEMANTIC_SEARCH_INDEX_VERSION).coerceAtMost(total)
        return SemanticSearchIndexProgress(processed = processed, total = total)
    }

    suspend fun messagesToIndex(limit: Int): List<MessageToIndex> =
        dao.getMessagesMissingEmbedding(
            modelVersion = SEMANTIC_SEARCH_INDEX_VERSION,
            limit = limit
        ).map { message -> MessageToIndex(messageId = message.messageId, text = message.toEmbeddingText()) }

    suspend fun save(messageId: String, embedding: FloatArray) {
        dao.upsertEmbedding(
            MessageSearchEmbeddingEntity(
                messageId = messageId,
                modelVersion = SEMANTIC_SEARCH_INDEX_VERSION,
                embedding = EmbeddingCodecMapper.encode(embedding)
            )
        )
    }

    suspend fun clear() {
        dao.deleteAllEmbeddings()
    }
}

/**
 * Version 2 embeds message metadata (sender and conversation) together with message text.
 * Changing the indexed representation must bump this version so the derived index rebuilds.
 */
internal const val SEMANTIC_SEARCH_INDEX_VERSION = 2
