package com.cbgm.sparrow.feature.safety.data.model

import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GeneratedMessageSafetyMlpModelTest {
    @Test
    fun generatedModelMatchesPinnedEmbeddingRuntime() {
        assertEquals(LocalEmbeddingModel.OUTPUT_DIMENSIONS, GeneratedMessageSafetyMlpModel.EMBEDDING_DIMENSIONS)
        assertEquals(LocalEmbeddingModel.MODEL_FILE_NAME, GeneratedMessageSafetyMlpModel.EMBEDDING_MODEL_ID)
        assertEquals(LocalEmbeddingModel.MODEL_SHA256, GeneratedMessageSafetyMlpModel.EMBEDDING_MODEL_SHA256)
        assertEquals("sentence_similarity", GeneratedMessageSafetyMlpModel.EMBEDDING_INPUT_MODE)
        assertFalse(GeneratedMessageSafetyMlpModel.TRAINING_DATASET_SHA256.isBlank())
    }
}
