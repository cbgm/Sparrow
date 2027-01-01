package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.messaging.domain.rule.RoutingIdGenerator
import okio.ByteString.Companion.toByteString

internal class Sha256RoutingIdDataSource(
    private val phoneNumberNormalizer: PhoneNumberNormalizer
) : RoutingIdGenerator {
    override fun deriveFromPhoneNumber(phoneNumber: String): Result<String> =
        safeCall(logFailure = false) {
            val normalizedPhoneNumber =
                phoneNumberNormalizer.normalize(phoneNumber = phoneNumber).getOrThrow()

            val digest =
                normalizedPhoneNumber
                    .encodeToByteArray()
                    .toByteString()
                    .sha256()
                    .base64Url()
                    .trimEnd('=')

            "$BOOTSTRAP_ROUTING_ID_PREFIX$digest"
        }

    override fun deriveFromSigningPublicKey(signingPublicKey: ByteArray): Result<String> =
        safeCall(logFailure = false) {
            require(signingPublicKey.isNotEmpty()) {
                "Signing public key must not be empty"
            }

            val digest =
                signingPublicKey
                    .toByteString()
                    .sha256()
                    .base64Url()
                    .trimEnd('=')

            "$DEVICE_ROUTING_ID_PREFIX$digest"
        }

    private companion object {
        const val BOOTSTRAP_ROUTING_ID_PREFIX = "scphone1_"
        const val DEVICE_ROUTING_ID_PREFIX = "scrouting1_"
    }
}
