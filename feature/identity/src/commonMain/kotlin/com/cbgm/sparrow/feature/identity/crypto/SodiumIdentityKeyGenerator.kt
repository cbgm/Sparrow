package com.cbgm.sparrow.feature.identity.crypto

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.ionspin.kotlin.crypto.box.Box
import com.ionspin.kotlin.crypto.signature.Signature

class SodiumIdentityKeyGenerator : IdentityKeyGenerator {
    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun generate(): Result<IdentityKeyPair> =
        safeSuspendCall(logFailure = false) {
            SodiumRuntime.initialize().getOrThrow()

            val encryptionKeyPair = Box.keypair()

            val signingKeyPair = Signature.keypair()

            IdentityKeyPair(
                encryptionPublicKey = encryptionKeyPair.publicKey,
                encryptionPrivateKey = encryptionKeyPair.secretKey,
                signingPublicKey = signingKeyPair.publicKey,
                signingPrivateKey = signingKeyPair.secretKey
            )
        }
}
