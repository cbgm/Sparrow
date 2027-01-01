package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityKeyDataSource
import com.cbgm.sparrow.feature.identity.domain.model.LocalPublicIdentity
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository

internal class LocalIdentityKeyRepositoryImpl(
    private val keyDataSource: LocalIdentityKeyDataSource
) : LocalIdentityKeyRepository {
    override suspend fun getLocalPublicIdentity(): Result<LocalPublicIdentity> = keyDataSource.getLocalPublicIdentity()

    override suspend fun getSigningKeyPair(): Result<LocalSigningKeyPair> = keyDataSource.getSigningKeyPair()

    override suspend fun getEncryptionKeyPair(): Result<LocalEncryptionKeyPair> = keyDataSource.getEncryptionKeyPair()

    override suspend fun getSigningPublicKey(): Result<ByteArray> = keyDataSource.getSigningPublicKey()
}
