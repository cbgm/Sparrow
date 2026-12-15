package com.cbgm.sparrow.feature.identity.domain.model

import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPair
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

/** This device's keys and its normalized phone number (null until one is set up). */
data class LocalDeviceIdentity(
    val signingKeyPair: LocalSigningKeyPair,
    val encryptionKeyPair: LocalEncryptionKeyPair,
    val phoneNumber: String?
)
