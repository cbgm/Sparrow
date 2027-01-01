package com.cbgm.sparrow.feature.embedding.data.datasource

import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType

internal interface TextEmbeddingLocalDataSource {
    suspend fun embed(
        text: String,
        inputType: EmbeddingInputType
    ): FloatArray

    fun close()
}
