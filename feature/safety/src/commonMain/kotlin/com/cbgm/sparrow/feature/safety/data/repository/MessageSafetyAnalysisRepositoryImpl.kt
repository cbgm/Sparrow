package com.cbgm.sparrow.feature.safety.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import com.cbgm.sparrow.feature.safety.data.datasource.MessageSafetyClassifier
import com.cbgm.sparrow.feature.safety.data.datasource.MessageSafetyStructuralAnalyzer
import com.cbgm.sparrow.feature.safety.data.model.GeneratedMessageSafetyMlpModel
import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyReason
import com.cbgm.sparrow.feature.safety.domain.repository.MessageSafetyAnalysisRepository

internal class MessageSafetyAnalysisRepositoryImpl(
    private val messageSafetyStructuralAnalyzer: MessageSafetyStructuralAnalyzer,
    private val messageSafetyClassifier: MessageSafetyClassifier
) : MessageSafetyAnalysisRepository {
    init {
        check(GeneratedMessageSafetyMlpModel.EMBEDDING_DIMENSIONS == LocalEmbeddingModel.OUTPUT_DIMENSIONS) {
            "Safety classifier expects ${GeneratedMessageSafetyMlpModel.EMBEDDING_DIMENSIONS} embedding dimensions, " +
                "but the local embedding runtime is configured for ${LocalEmbeddingModel.OUTPUT_DIMENSIONS}"
        }
        check(GeneratedMessageSafetyMlpModel.EMBEDDING_MODEL_SHA256 == LocalEmbeddingModel.MODEL_SHA256) {
            "Safety classifier was trained against a different EmbeddingGemma model"
        }
    }

    override suspend fun analyze(text: String, embedding: FloatArray?): Result<Set<MessageSafetyReason>> =
        safeSuspendCall {
            linkedSetOf<MessageSafetyReason>().apply {
                addAll(messageSafetyStructuralAnalyzer(text))
                embedding?.let { addAll(messageSafetyClassifier.classify(it)) }
            }
        }
}
