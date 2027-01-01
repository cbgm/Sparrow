package com.cbgm.sparrow.feature.embedding.domain.rule

import kotlin.math.sqrt

internal fun FloatArray.normalizedPrefix(size: Int): FloatArray {
    require(size > 0 && size <= this.size)
    val result = copyOf(size)
    var squaredNorm = 0.0
    result.forEach { value -> squaredNorm += value * value }
    val norm = sqrt(squaredNorm).toFloat()
    if (norm == 0f) return result
    for (index in result.indices) {
        result[index] /= norm
    }
    return result
}
