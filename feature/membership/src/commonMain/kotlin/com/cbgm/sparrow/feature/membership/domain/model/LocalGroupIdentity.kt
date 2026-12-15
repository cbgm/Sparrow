package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.protocol.identity.LocalPublicIdentity
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

/** This device as a group member: its keys and phone number, loaded from identity by the use case. */
data class LocalGroupIdentity(
    val publicIdentity: LocalPublicIdentity,
    val signingKeyPair: LocalSigningKeyPair,
    val phoneNumber: String
)
