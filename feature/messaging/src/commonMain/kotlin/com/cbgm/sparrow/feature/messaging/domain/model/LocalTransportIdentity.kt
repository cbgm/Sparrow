package com.cbgm.sparrow.feature.messaging.domain.model

import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPair
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

/**
 * What the network needs about this device: the keys its routing ID derives from and that sign and open invitation
 * letters and alias claims, and the phone number its phone alias derives from. Handed in from above; messaging never
 * reads identity data itself.
 */
data class LocalTransportIdentity(
    val signingKeyPair: LocalSigningKeyPair,
    val encryptionKeyPair: LocalEncryptionKeyPair,
    val phoneNumber: String?
)
