package com.cbgm.sparrow.feature.embedding.device

import android.content.Context
import android.os.ParcelFileDescriptor
import com.cbgm.sparrow.feature.embedding.data.datasource.TextEmbeddingLocalDataSource
import com.cbgm.sparrow.feature.embedding.domain.model.EmbeddingInputType
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class MediaPipeTextEmbeddingDataSource(
    private val context: Context,
    private val modelDataSource: AndroidEmbeddingModelLocalDataSource
) : TextEmbeddingLocalDataSource {
    private val inferenceLock = Any()
    private var textEmbedder: TextEmbedder? = null
    private var modelFileDescriptor: ParcelFileDescriptor? = null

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
            synchronized(inferenceLock) {
                requireEmbedder().embed(formatted).embeddingResult().embeddings().first().floatEmbedding()
            }
        }

    override fun close() {
        synchronized(inferenceLock) {
            textEmbedder?.close()
            textEmbedder = null
            modelFileDescriptor?.close()
            modelFileDescriptor = null
        }
    }

    private fun requireEmbedder(): TextEmbedder {
        textEmbedder?.let { return it }

        val descriptor =
            ParcelFileDescriptor.open(
                modelDataSource.requireVerifiedModelFile(),
                ParcelFileDescriptor.MODE_READ_ONLY
            )

        return try {
            val baseOptions =
                BaseOptions.builder().setModelAssetFileDescriptor(descriptor.fd).build()
            val options =
                TextEmbedder.TextEmbedderOptions.builder().setBaseOptions(baseOptions).build()

            TextEmbedder.createFromOptions(context, options).also { embedder ->
                modelFileDescriptor = descriptor
                textEmbedder = embedder
            }
        } catch (throwable: Throwable) {
            descriptor.close()
            throw throwable
        }
    }
}
