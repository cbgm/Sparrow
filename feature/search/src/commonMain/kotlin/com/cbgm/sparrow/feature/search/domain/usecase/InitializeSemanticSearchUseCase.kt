package com.cbgm.sparrow.feature.search.domain.usecase

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModelState
import com.cbgm.sparrow.feature.embedding.domain.usecase.ObserveLocalEmbeddingStateUseCase
import com.cbgm.sparrow.feature.search.domain.repository.SemanticSearchRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class InitializeSemanticSearchUseCase(
    private val observeLocalEmbeddingState: ObserveLocalEmbeddingStateUseCase,
    private val semanticSearchRepository: SemanticSearchRepository,
    private val prepareSemanticSearch: PrepareSemanticSearchUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    suspend operator fun invoke(): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            synchronizeCurrentState()
            applicationScope.launch {
                observeLocalEmbeddingState().collectLatest { localState ->
                    when {
                        !localState.semanticSearchEnabled ->
                            semanticSearchRepository.disable().getOrThrow()
                        localState.modelState is LocalEmbeddingModelState.Ready ->
                            prepareSemanticSearch().getOrThrow()
                    }
                }
            }
        }

    private suspend fun synchronizeCurrentState() {
        val localState = observeLocalEmbeddingState().value
        when {
            !localState.semanticSearchEnabled -> semanticSearchRepository.disable().getOrThrow()
            localState.modelState is LocalEmbeddingModelState.Ready ->
                prepareSemanticSearch().getOrThrow()
        }
    }
}
