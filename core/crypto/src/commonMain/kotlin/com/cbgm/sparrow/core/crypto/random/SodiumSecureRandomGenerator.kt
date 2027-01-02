package com.cbgm.sparrow.core.crypto.random

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.ionspin.kotlin.crypto.util.LibsodiumRandom

class SodiumSecureRandomGenerator : SecureRandomGenerator {
    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun generateBytes(size: Int): Result<ByteArray> =
        safeSuspendCall(logFailure = false) {
            require(size > 0) {
                "Random byte count must be positive"
            }

            SodiumRuntime.initialize().getOrThrow()
            LibsodiumRandom.buf(size).toByteArray()
        }
}
