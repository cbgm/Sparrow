package com.cbgm.sparrow.feature.embedding.device

/**
 * MediaPipe's text embedder on iOS. MediaPipe comes to the iOS app as a Swift package, so the app implements this in
 * Swift and hands it over when it starts (see the Shared framework's OnDeviceTextEmbedding).
 */
interface TextEmbeddingEngine {
    /** Loads the MediaPipe model file at [modelPath]; throws when it can't. */
    fun load(modelPath: String)

    /** The embedding of [text] by the loaded model; throws when there is none or it fails. */
    fun embed(text: String): FloatArray

    fun close()
}
