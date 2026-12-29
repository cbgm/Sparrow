package com.cbgm.sparrow.device

import com.cbgm.sparrow.feature.embedding.device.TextEmbeddingEngine

/**
 * What the iOS app implements in Swift (MediaPipeTextEmbedding.swift) with MediaPipe Tasks Text from Swift Package
 * Manager; see [TextEmbeddingEngine] for the calls. It is declared here, in the module that makes the Shared framework,
 * so Swift sees it under this plain name.
 */
interface OnDeviceTextEmbedding {
    /** Loads the model file at [modelPath]; null when that worked, otherwise why it did not. */
    fun load(modelPath: String): String?

    /** The embedding of [text], or null when no model is loaded or it failed. */
    fun embed(text: String): FloatArray?

    fun close()
}

internal fun OnDeviceTextEmbedding.asTextEmbeddingEngine(): TextEmbeddingEngine {
    val embedding = this
    return object : TextEmbeddingEngine {
        override fun load(modelPath: String) {
            embedding.load(modelPath)?.let { reason -> error("The embedding model could not be loaded: $reason") }
        }

        override fun embed(text: String): FloatArray =
            checkNotNull(embedding.embed(text)) { "The embedding model could not embed the text" }

        override fun close() = embedding.close()
    }
}
