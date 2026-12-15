package com.cbgm.sparrow.feature.safety.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import com.cbgm.sparrow.feature.embedding.domain.usecase.EmbedTextUseCase
import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyAssessment
import com.cbgm.sparrow.feature.safety.domain.repository.MessageSafetyAnalysisRepository

class AnalyzeMessageSafetyUseCase(
    private val repository: MessageSafetyAnalysisRepository,
    private val embedText: EmbedTextUseCase
) {
    suspend operator fun invoke(text: String): Result<MessageSafetyAssessment> =
        safeSuspendCall(logFailure = false) {
            val normalizedText = text.trim()
            val embedding =
                if (normalizedText.isEmpty()) {
                    null
                } else {
                    embedText(
                        text = normalizedText,
                        inputType = EmbeddingInputType.SEMANTIC_SIMILARITY,
                        dimensions = LocalEmbeddingModel.OUTPUT_DIMENSIONS
                    ).getOrThrow()
                }
            val reasons = repository.analyze(text, embedding).getOrThrow()
            if (reasons.isEmpty()) {
                MessageSafetyAssessment.Safe
            } else {
                MessageSafetyAssessment(reasons = reasons)
            }
        }
}
