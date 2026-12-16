package com.cbgm.sparrow.feature.search.domain.repository

import com.cbgm.sparrow.feature.search.domain.model.MessageSearchResult
import com.cbgm.sparrow.feature.search.domain.model.MessageToIndex
import com.cbgm.sparrow.feature.search.domain.model.SemanticSearchIndexProgress
import com.cbgm.sparrow.feature.search.domain.model.SemanticSearchState
import kotlinx.coroutines.flow.StateFlow

interface SemanticSearchRepository {
    val state: StateFlow<SemanticSearchState>

    fun updateState(state: SemanticSearchState)

    /** Removes embeddings made for an older index version. */
    suspend fun deleteOutdatedIndex(): Result<Unit>

    suspend fun getIndexProgress(): Result<SemanticSearchIndexProgress>

    suspend fun getMessagesToIndex(limit: Int): Result<List<MessageToIndex>>

    suspend fun saveEmbedding(messageId: String, embedding: FloatArray): Result<Unit>

    suspend fun disable(): Result<Unit>

    suspend fun search(
        query: String,
        queryEmbedding: FloatArray,
        conversationId: String? = null,
        limit: Int = 30
    ): Result<List<MessageSearchResult>>
}
