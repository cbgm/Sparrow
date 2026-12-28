package com.cbgm.sparrow.feature.embedding.data.platform

import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType

/** No embedding model on iOS yet ([IosEmbeddingModelLocalDataSource] never reports one ready), so nothing is embedded. */
class IosLocalTextEmbedder : LocalTextEmbedder {
    override suspend fun embed(
        text: String,
        inputType: EmbeddingInputType
    ): FloatArray = throw UnsupportedOperationException("The embedding model is not available on iOS yet")

    override fun close() = Unit
}
