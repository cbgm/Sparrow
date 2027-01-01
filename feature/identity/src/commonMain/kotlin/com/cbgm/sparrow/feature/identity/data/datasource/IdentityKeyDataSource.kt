package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.feature.identity.data.dto.IdentityKeyPairDto

internal interface IdentityKeyDataSource {
    /**
     * Generates:
     *
     * - an X25519/Curve25519 encryption key pair;
     * - an Ed25519 signing key pair.
     */
    @OptIn(ExperimentalUnsignedTypes::class)
    suspend fun generate(): Result<IdentityKeyPairDto>
}
