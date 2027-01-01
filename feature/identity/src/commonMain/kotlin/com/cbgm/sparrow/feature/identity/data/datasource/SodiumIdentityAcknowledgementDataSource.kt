package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.crypto.error.SignatureVerificationException
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.data.mapper.IdentityAcknowledgementPayloadMapper
import com.ionspin.kotlin.crypto.signature.Signature

internal class SodiumIdentityAcknowledgementDataSource(
    private val identityAcknowledgementPayloadMapper: IdentityAcknowledgementPayloadMapper
) : IdentityAcknowledgementDataSource {
    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun sign(
        acknowledgedEncryptionPublicKey: ByteArray,
        acknowledgedSigningPublicKey: ByteArray,
        senderSigningPublicKey: ByteArray,
        senderSigningPrivateKey: ByteArray
    ): Result<ByteArray> =
        safeSuspendCall(logFailure = false) {
            SodiumRuntime.initialize().getOrThrow()

            require(senderSigningPrivateKey.isNotEmpty()) {
                "Sender signing private key must not be empty"
            }

            val payload =
                identityAcknowledgementPayloadMapper.encode(
                    acknowledgedEncryptionPublicKey = acknowledgedEncryptionPublicKey,
                    acknowledgedSigningPublicKey = acknowledgedSigningPublicKey,
                    senderSigningPublicKey = senderSigningPublicKey
                )

            Signature
                .detached(
                    message = payload.toUByteArray(),
                    secretKey = senderSigningPrivateKey.toUByteArray()
                ).toByteArray()
        }

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun verify(
        acknowledgedEncryptionPublicKey: ByteArray,
        acknowledgedSigningPublicKey: ByteArray,
        senderSigningPublicKey: ByteArray,
        signature: ByteArray
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            SodiumRuntime.initialize().getOrThrow()

            require(signature.isNotEmpty()) {
                "Acknowledgement signature must not be empty"
            }

            val payload =
                identityAcknowledgementPayloadMapper.encode(
                    acknowledgedEncryptionPublicKey = acknowledgedEncryptionPublicKey,
                    acknowledgedSigningPublicKey = acknowledgedSigningPublicKey,
                    senderSigningPublicKey = senderSigningPublicKey
                )

            try {
                Signature.verifyDetached(
                    signature = signature.toUByteArray(),
                    message = payload.toUByteArray(),
                    publicKey = senderSigningPublicKey.toUByteArray()
                )
            } catch (error: Throwable) {
                throw SignatureVerificationException(error)
            }
        }
}
