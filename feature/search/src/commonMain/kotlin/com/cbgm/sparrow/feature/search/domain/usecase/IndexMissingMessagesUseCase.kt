package com.cbgm.sparrow.feature.search.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.cbgm.sparrow.feature.embedding.domain.usecase.EmbedTextUseCase
import com.cbgm.sparrow.feature.search.domain.model.SemanticSearchIndex
import com.cbgm.sparrow.feature.search.domain.repository.SemanticSearchRepository

/** Embeds every message that has no semantic search embedding yet; [onProgress] gets processed and total counts. */
class IndexMissingMessagesUseCase(
    private val repository: SemanticSearchRepository,
    private val embedText: EmbedTextUseCase
) {
    suspend operator fun invoke(onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val progress = repository.getIndexProgress().getOrThrow()
            var processed = progress.processed
            onProgress(processed, progress.total)

            while (true) {
                val messages = repository.getMessagesToIndex(SemanticSearchIndex.BATCH_SIZE).getOrThrow()
                if (messages.isEmpty()) break

                messages.forEach { message ->
                    val embedding =
                        embedText(
                            text = message.text,
                            inputType = EmbeddingInputType.DOCUMENT,
                            dimensions = SemanticSearchIndex.EMBEDDING_DIMENSIONS
                        ).getOrThrow()
                    repository.saveEmbedding(message.messageId, embedding).getOrThrow()
                    processed++
                    onProgress(processed, progress.total)
                }
            }
        }
}
