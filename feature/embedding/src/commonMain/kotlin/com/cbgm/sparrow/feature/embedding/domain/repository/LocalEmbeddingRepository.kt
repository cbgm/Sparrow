package com.cbgm.sparrow.feature.embedding.domain.repository

import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingFeature
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingState
import kotlinx.coroutines.flow.StateFlow

interface LocalEmbeddingRepository {
    val state: StateFlow<LocalEmbeddingState>

    suspend fun initialize(): Result<Unit>

    suspend fun setFeatureEnabled(
        feature: LocalEmbeddingFeature,
        enabled: Boolean
    ): Result<Unit>

    /** Embeds [text] for [inputType], cut to its first [dimensions] values and normalized. */
    suspend fun embed(
        text: String,
        inputType: EmbeddingInputType,
        dimensions: Int
    ): Result<FloatArray>
}
