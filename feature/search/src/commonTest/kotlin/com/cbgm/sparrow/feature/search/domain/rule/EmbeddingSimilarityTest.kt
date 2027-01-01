package com.cbgm.sparrow.feature.search.domain.rule

import kotlin.test.Test
import kotlin.test.assertTrue

class EmbeddingSimilarityTest {
    @Test
    fun cosineSimilarity_returnsOneForSameDirection() {
        val first = floatArrayOf(1f, 2f, 3f)
        val second = floatArrayOf(2f, 4f, 6f)

        assertTrue(cosineSimilarity(first, second) > 0.9999f)
    }
}
