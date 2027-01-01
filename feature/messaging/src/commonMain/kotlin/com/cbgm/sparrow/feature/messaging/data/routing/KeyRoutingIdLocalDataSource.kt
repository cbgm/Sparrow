package com.cbgm.sparrow.feature.messaging.data.routing

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.identity.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.domain.rule.RoutingIdGenerator

/** Derives this device's routing ID from its signing key and its phone alias from its phone number. */
internal class KeyRoutingIdLocalDataSource(
    private val localIdentity: LocalTransportIdentityDataSource,
    private val routingIdGenerator: RoutingIdGenerator
) : RoutingIdLocalDataSource {
    override suspend fun getLocalRoutingId(): Result<String> =
        safeSuspendCall(logFailure = false) {
            routingIdGenerator
                .deriveFromSigningPublicKey(signingPublicKey = localIdentity.require().signingKeyPair.publicKey)
                .getOrThrow()
        }

    override suspend fun getLocalBootstrapRoutingId(): Result<String> =
        safeSuspendCall(logFailure = false) {
            val localPhoneNumber =
                checkNotNull(localIdentity.require().phoneNumber) { "Local phone number has not been configured" }
            routingIdGenerator.deriveFromPhoneNumber(localPhoneNumber).getOrThrow()
        }
}
