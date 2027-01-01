package com.cbgm.sparrow.feature.identity.data.datasource

internal interface IdentityAcknowledgementDataSource {
    suspend fun sign(
        acknowledgedEncryptionPublicKey: ByteArray,
        acknowledgedSigningPublicKey: ByteArray,
        senderSigningPublicKey: ByteArray,
        senderSigningPrivateKey: ByteArray
    ): Result<ByteArray>

    suspend fun verify(
        acknowledgedEncryptionPublicKey: ByteArray,
        acknowledgedSigningPublicKey: ByteArray,
        senderSigningPublicKey: ByteArray,
        signature: ByteArray
    ): Result<Unit>
}
