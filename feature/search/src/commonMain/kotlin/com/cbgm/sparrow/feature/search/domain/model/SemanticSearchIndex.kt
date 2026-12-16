package com.cbgm.sparrow.feature.search.domain.model

import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel

object SemanticSearchIndex {
    const val EMBEDDING_DIMENSIONS = LocalEmbeddingModel.OUTPUT_DIMENSIONS
    const val BATCH_SIZE = 32
}
