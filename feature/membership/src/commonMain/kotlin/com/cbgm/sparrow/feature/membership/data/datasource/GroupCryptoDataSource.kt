package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.data.dto.GroupCiphertextDto

internal interface GroupCryptoDataSource {
    suspend fun generateGroupKey(): Result<ByteArray>

    suspend fun generateInvitationChallenge(): Result<ByteArray>

    suspend fun wrapGroupKey(
        groupKey: ByteArray,
        recipientEncryptionPublicKey: ByteArray
    ): Result<ByteArray>

    suspend fun unwrapGroupKey(
        wrappedGroupKey: ByteArray,
        localEncryptionPublicKey: ByteArray,
        localEncryptionPrivateKey: ByteArray
    ): Result<ByteArray>

    suspend fun encryptMessage(
        plaintext: ByteArray,
        associatedData: ByteArray,
        groupKey: ByteArray
    ): Result<GroupCiphertextDto>

    suspend fun decryptMessage(
        ciphertext: GroupCiphertextDto,
        associatedData: ByteArray,
        groupKey: ByteArray
    ): Result<ByteArray>

    suspend fun sign(
        payload: ByteArray,
        signingPrivateKey: ByteArray
    ): Result<ByteArray>

    suspend fun verify(
        payload: ByteArray,
        signature: ByteArray,
        signingPublicKey: ByteArray
    ): Result<Unit>
}
