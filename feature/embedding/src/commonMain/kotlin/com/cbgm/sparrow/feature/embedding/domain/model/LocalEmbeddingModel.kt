package com.cbgm.sparrow.feature.embedding.domain.model

object LocalEmbeddingModel {
    const val OUTPUT_DIMENSIONS = 128
    const val MODEL_FILE_NAME = "embedding_gemma.task"
    const val MODEL_SHA256 = "913b7a1edc7c7c3d1da3979ec1d0648ed9e0a370f181bb59ab177ca4b97707ad"
    const val MODEL_URL =
        "https://storage.googleapis.com/mediapipe-models/text_embedder/embedding_gemma/int4int8/latest/embedding_gemma.task"
}
