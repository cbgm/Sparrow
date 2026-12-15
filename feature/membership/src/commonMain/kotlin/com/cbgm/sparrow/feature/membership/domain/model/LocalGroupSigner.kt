package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.protocol.identity.LocalPublicIdentity
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair

/** This device's keys as group operations sign and identify with them; loaded from identity by the use case. */
data class LocalGroupSigner(
    val publicIdentity: LocalPublicIdentity,
    val signingKeyPair: LocalSigningKeyPair
)
