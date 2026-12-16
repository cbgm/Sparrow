package com.cbgm.sparrow.feature.embedding.domain.usecase

import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.cbgm.sparrow.feature.embedding.domain.repository.LocalEmbeddingRepository

class EmbedTextUseCase(
    private val repository: LocalEmbeddingRepository
) {
    suspend operator fun invoke(
        text: String,
        inputType: EmbeddingInputType,
        dimensions: Int
    ): Result<FloatArray> = repository.embed(text = text, inputType = inputType, dimensions = dimensions)
}
