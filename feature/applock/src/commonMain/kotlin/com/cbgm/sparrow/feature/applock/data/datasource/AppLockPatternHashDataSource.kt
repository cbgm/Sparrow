package com.cbgm.sparrow.feature.applock.data.datasource

/** Derives the stored verifier of a pattern; the pattern itself is never stored. */
internal fun interface AppLockPatternHashDataSource {
    /** [encodedPattern]: the pattern length followed by its dot indices. Returns [VERIFIER_SIZE] bytes. */
    suspend fun derive(encodedPattern: ByteArray, salt: ByteArray): ByteArray

    companion object {
        const val SALT_SIZE = 16
        const val VERIFIER_SIZE = 32
    }
}
