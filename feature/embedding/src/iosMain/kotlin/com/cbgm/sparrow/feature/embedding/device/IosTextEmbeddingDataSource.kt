package com.cbgm.sparrow.feature.embedding.device

import com.cbgm.sparrow.feature.embedding.data.datasource.TextEmbeddingLocalDataSource
import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Embeds text with EmbeddingGemma through MediaPipe ([engine]), with the same prompts as MediaPipeTextEmbeddingDataSource. */
internal class IosTextEmbeddingDataSource(
    private val engine: TextEmbeddingEngine,
    private val modelFiles: IosLocalEmbeddingModelFiles
) : TextEmbeddingLocalDataSource {
    private val inferenceMutex = Mutex()
    private var isLoaded = false

    override suspend fun embed(
        text: String,
        inputType: EmbeddingInputType
    ): FloatArray =
        withContext(Dispatchers.Default) {
            val formatted =
                when (inputType) {
                    EmbeddingInputType.QUERY -> "task: search result | query: $text"
                    EmbeddingInputType.DOCUMENT -> "title: none | text: $text"
                    EmbeddingInputType.SEMANTIC_SIMILARITY -> "task: sentence similarity | query: $text"
                }
            inferenceMutex.withLock {
                if (!isLoaded) {
                    engine.load(modelFiles.requireVerifiedModelFile().toString())
                    isLoaded = true
                }
                engine.embed(formatted)
            }
        }

    override fun close() {
        isLoaded = false
        engine.close()
    }
}
