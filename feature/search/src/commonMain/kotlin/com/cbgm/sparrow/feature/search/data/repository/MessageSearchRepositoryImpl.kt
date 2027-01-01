package com.cbgm.sparrow.feature.search.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.search.data.datasource.MessageSearchLocalDataSource
import com.cbgm.sparrow.feature.search.data.mapper.toMessageSearchResult
import com.cbgm.sparrow.feature.search.domain.model.MessageSearchResult
import com.cbgm.sparrow.feature.search.domain.repository.MessageSearchRepository

internal class MessageSearchRepositoryImpl(
    private val localDataSource: MessageSearchLocalDataSource
) : MessageSearchRepository {
    override suspend fun search(
        query: String,
        conversationId: String?,
        limit: Int
    ): Result<List<MessageSearchResult>> =
        safeSuspendCall {
            val normalizedQuery = query.trim()
            if (normalizedQuery.isEmpty()) return@safeSuspendCall emptyList()

            localDataSource
                .searchExactMessages(
                    query = normalizedQuery,
                    conversationId = conversationId,
                    limit = limit.coerceAtLeast(1)
                ).map { it.toMessageSearchResult() }
        }
}
