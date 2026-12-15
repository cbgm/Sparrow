package com.cbgm.sparrow.feature.identity.domain.repository

import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPair
import com.cbgm.sparrow.protocol.identity.LocalPublicIdentity
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

/** The keys of this device's identity, for everything that signs, decrypts or derives routing IDs. */
interface LocalIdentityKeyRepository {
    suspend fun getLocalPublicIdentity(): Result<LocalPublicIdentity>

    suspend fun getSigningKeyPair(): Result<LocalSigningKeyPair>

    suspend fun getEncryptionKeyPair(): Result<LocalEncryptionKeyPair>

    suspend fun getSigningPublicKey(): Result<ByteArray>
}
