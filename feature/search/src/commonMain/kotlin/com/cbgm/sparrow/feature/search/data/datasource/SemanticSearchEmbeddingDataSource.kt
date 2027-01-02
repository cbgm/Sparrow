package com.cbgm.sparrow.feature.search.data.datasource

import com.cbgm.sparrow.feature.search.data.mapper.EmbeddingCodecMapper
import com.cbgm.sparrow.feature.search.domain.rule.cosineSimilarity

internal class SemanticSearchEmbeddingDataSource {
    fun similarity(
        queryEmbedding: FloatArray,
        storedEmbedding: ByteArray
    ): Float =
        cosineSimilarity(
            queryEmbedding,
            EmbeddingCodecMapper.decode(storedEmbedding)
        )
}
