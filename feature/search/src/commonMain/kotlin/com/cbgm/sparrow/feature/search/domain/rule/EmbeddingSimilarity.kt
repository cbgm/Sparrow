package com.cbgm.sparrow.feature.search.domain.rule

import kotlin.math.sqrt

internal fun cosineSimilarity(
    first: FloatArray,
    second: FloatArray
): Float {
    val size = minOf(first.size, second.size)
    if (size == 0) return 0f
    var dot = 0f
    var firstNorm = 0f
    var secondNorm = 0f
    for (index in 0 until size) {
        val a = first[index]
        val b = second[index]
        dot += a * b
        firstNorm += a * a
        secondNorm += b * b
    }
    if (firstNorm == 0f || secondNorm == 0f) return 0f
    return dot / (sqrt(firstNorm) * sqrt(secondNorm))
}
