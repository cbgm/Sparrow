package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.data.dto.IdentityKeyPairDto
import com.ionspin.kotlin.crypto.box.Box
import com.ionspin.kotlin.crypto.signature.Signature

internal class SodiumIdentityKeyDataSource : IdentityKeyDataSource {
    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun generate(): Result<IdentityKeyPairDto> =
        safeSuspendCall(logFailure = false) {
            SodiumRuntime.initialize().getOrThrow()

            val encryptionKeyPair = Box.keypair()

            val signingKeyPair = Signature.keypair()

            IdentityKeyPairDto(
                encryptionPublicKey = encryptionKeyPair.publicKey,
                encryptionPrivateKey = encryptionKeyPair.secretKey,
                signingPublicKey = signingKeyPair.publicKey,
                signingPrivateKey = signingKeyPair.secretKey
            )
        }
}
