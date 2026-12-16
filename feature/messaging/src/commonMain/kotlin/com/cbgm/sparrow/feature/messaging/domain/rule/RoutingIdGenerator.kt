package com.cbgm.sparrow.feature.messaging.domain.rule

interface RoutingIdGenerator {
    fun deriveFromPhoneNumber(phoneNumber: String): Result<String>

    fun deriveFromSigningPublicKey(signingPublicKey: ByteArray): Result<String>
}
