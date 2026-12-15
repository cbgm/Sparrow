package com.cbgm.sparrow.feature.safety.domain.usecase

import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingFeature
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingState
import com.cbgm.sparrow.feature.embedding.domain.repository.LocalEmbeddingRepository
import com.cbgm.sparrow.feature.embedding.domain.usecase.EmbedTextUseCase
import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyAssessment
import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyReason
import com.cbgm.sparrow.feature.safety.domain.repository.MessageSafetyAnalysisRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnalyzeMessageSafetyUseCaseTest {
    @Test
    fun returnsAssessmentFromAnalysisRepository() = runTest {
        val expectedReasons =
            linkedSetOf(
                MessageSafetyReason.CREDENTIAL_REQUEST,
                MessageSafetyReason.URL_SHORTENER,
                MessageSafetyReason.SUSPICIOUS_LINK
            )
        val useCase = AnalyzeMessageSafetyUseCase(FakeAnalysisRepository(expectedReasons), EmbedTextUseCase(FakeEmbeddings()))

        val result = useCase("Open https://bit.ly/account-check").getOrThrow()

        assertEquals(MessageSafetyAssessment(expectedReasons), result)
    }

    @Test
    fun returnsSafeAssessmentWhenRepositoryFindsNoReasons() = runTest {
        val useCase = AnalyzeMessageSafetyUseCase(FakeAnalysisRepository(emptySet()), EmbedTextUseCase(FakeEmbeddings()))

        assertEquals(MessageSafetyAssessment.Safe, useCase("ordinary message").getOrThrow())
    }

    @Test
    fun blankTextDoesNotRunEmbeddingInference() = runTest {
        val embeddings = FakeEmbeddings()
        val analysis = FakeAnalysisRepository(emptySet())

        AnalyzeMessageSafetyUseCase(analysis, EmbedTextUseCase(embeddings))("   ").getOrThrow()

        assertEquals(0, embeddings.calls)
        assertNull(analysis.lastEmbedding)
    }

    @Test
    fun usesSemanticSimilarityEmbeddingOfTrimmedText() = runTest {
        val embeddings = FakeEmbeddings()
        val analysis = FakeAnalysisRepository(emptySet())

        AnalyzeMessageSafetyUseCase(analysis, EmbedTextUseCase(embeddings))("  ordinary message  ").getOrThrow()

        assertEquals(EmbeddingInputType.SEMANTIC_SIMILARITY, embeddings.lastInputType)
        assertEquals("ordinary message", embeddings.lastText)
        assertEquals(LocalEmbeddingModel.OUTPUT_DIMENSIONS, analysis.lastEmbedding?.size)
    }
}

private class FakeAnalysisRepository(
    private val reasons: Set<MessageSafetyReason>
) : MessageSafetyAnalysisRepository {
    var lastEmbedding: FloatArray? = null
        private set

    override suspend fun analyze(text: String, embedding: FloatArray?): Result<Set<MessageSafetyReason>> {
        lastEmbedding = embedding
        return Result.success(reasons)
    }
}

private class FakeEmbeddings : LocalEmbeddingRepository {
    var calls: Int = 0
        private set
    var lastText: String? = null
        private set
    var lastInputType: EmbeddingInputType? = null
        private set

    override val state: StateFlow<LocalEmbeddingState> = MutableStateFlow(LocalEmbeddingState())

    override suspend fun initialize(): Result<Unit> = Result.success(Unit)

    override suspend fun setFeatureEnabled(feature: LocalEmbeddingFeature, enabled: Boolean): Result<Unit> =
        Result.success(Unit)

    override suspend fun embed(text: String, inputType: EmbeddingInputType, dimensions: Int): Result<FloatArray> {
        calls += 1
        lastText = text
        lastInputType = inputType
        return Result.success(FloatArray(dimensions) { 1f })
    }
}
