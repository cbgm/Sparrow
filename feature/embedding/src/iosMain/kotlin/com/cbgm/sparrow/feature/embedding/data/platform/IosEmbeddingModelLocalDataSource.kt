package com.cbgm.sparrow.feature.embedding.data.platform

/** The on-device embedding model runs on MediaPipe, which Sparrow has only on Android so far: iOS reports no model. */
class IosEmbeddingModelLocalDataSource : EmbeddingModelLocalDataSource {
    override suspend fun isModelReady(): Boolean = false

    override suspend fun downloadAndVerify(onProgress: (Float?) -> Unit): Unit =
        throw UnsupportedOperationException("The embedding model is not available on iOS yet")

    override suspend fun deleteModel() = Unit
}
