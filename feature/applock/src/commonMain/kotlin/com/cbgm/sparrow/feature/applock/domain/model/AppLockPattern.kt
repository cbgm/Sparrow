package com.cbgm.sparrow.feature.applock.domain.model

/** A pattern on the 3×3 grid: the indices (0–8) of the dots in the order they were drawn. */
object AppLockPattern {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 9
    private const val DOT_COUNT = 9

    fun isValid(pattern: List<Int>): Boolean =
        pattern.size in MIN_LENGTH..MAX_LENGTH &&
            pattern.all { it in 0 until DOT_COUNT } &&
            pattern.toSet().size == pattern.size
}
