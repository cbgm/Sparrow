package com.cbgm.sparrow.feature.embedding.domain.rule

import kotlin.test.Test
import kotlin.test.assertEquals

class EmbeddingMathTest {
    @Test
    fun normalizedPrefix_truncatesAndNormalizes() {
        val result = floatArrayOf(3f, 4f, 12f).normalizedPrefix(2)

        assertEquals(2, result.size)
        assertEquals(0.6f, result[0], absoluteTolerance = 0.0001f)
        assertEquals(0.8f, result[1], absoluteTolerance = 0.0001f)
    }
}
