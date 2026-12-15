package com.cbgm.sparrow.feature.search.domain.usecase

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.search.domain.model.SemanticSearchState
import com.cbgm.sparrow.feature.search.domain.repository.SemanticSearchRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Rebuilds the semantic search index; a failure ends in [SemanticSearchState.Failed] instead of an error. */
class PrepareSemanticSearchUseCase(
    private val repository: SemanticSearchRepository,
    private val indexMissingMessages: IndexMissingMessagesUseCase
) {
    private val preparing = Mutex()

    suspend operator fun invoke(): Result<Unit> =
        safeSuspendCall {
            preparing.withLock {
                if (repository.state.value is SemanticSearchState.Ready) return@withLock

                try {
                    repository.updateState(SemanticSearchState.Preparing)
                    repository.deleteOutdatedIndex().getOrThrow()
                    indexMissingMessages { processed, total ->
                        repository.updateState(SemanticSearchState.BuildingIndex(processed, total))
                    }.getOrThrow()
                    repository.updateState(SemanticSearchState.Ready)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    SparrowLog.error("PrepareSemanticSearchUseCase", "Semantic search setup failed", throwable)
                    repository.updateState(
                        SemanticSearchState.Failed(throwable.message ?: "Semantic search setup failed")
                    )
                }
            }
        }
}
