package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityKeyDataSource
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository
import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPair
import com.cbgm.sparrow.protocol.identity.LocalPublicIdentity
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

internal class LocalIdentityKeyRepositoryImpl(
    private val keyDataSource: LocalIdentityKeyDataSource
) : LocalIdentityKeyRepository {
    override suspend fun getLocalPublicIdentity(): Result<LocalPublicIdentity> = keyDataSource.getLocalPublicIdentity()

    override suspend fun getSigningKeyPair(): Result<LocalSigningKeyPair> = keyDataSource.getSigningKeyPair()

    override suspend fun getEncryptionKeyPair(): Result<LocalEncryptionKeyPair> = keyDataSource.getEncryptionKeyPair()

    override suspend fun getSigningPublicKey(): Result<ByteArray> = keyDataSource.getSigningPublicKey()
}
