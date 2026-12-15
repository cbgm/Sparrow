package com.cbgm.sparrow.feature.search.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingFeature
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModelState
import com.cbgm.sparrow.feature.embedding.domain.usecase.ObserveLocalEmbeddingStateUseCase
import com.cbgm.sparrow.feature.embedding.domain.usecase.SetLocalEmbeddingFeatureEnabledUseCase
import com.cbgm.sparrow.feature.search.domain.repository.SemanticSearchRepository

class SetSemanticSearchEnabledUseCase(
    private val setLocalEmbeddingFeatureEnabled: SetLocalEmbeddingFeatureEnabledUseCase,
    private val observeLocalEmbeddingState: ObserveLocalEmbeddingStateUseCase,
    private val semanticSearchRepository: SemanticSearchRepository,
    private val prepareSemanticSearch: PrepareSemanticSearchUseCase
) {
    suspend operator fun invoke(enabled: Boolean): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            setLocalEmbeddingFeatureEnabled(
                LocalEmbeddingFeature.MESSAGE_SEARCH,
                enabled
            ).getOrThrow()

            if (!enabled) {
                semanticSearchRepository.disable().getOrThrow()
                return@safeSuspendCall
            }

            if (observeLocalEmbeddingState().value.modelState is LocalEmbeddingModelState.Ready) {
                prepareSemanticSearch().getOrThrow()
            }
        }
}
