package com.cbgm.sparrow.feature.transport.data.controlplane

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * The encodings the Directory and the Control Planes sign with, shared by the Directory list and the vouches: canonical
 * unpadded base64url, X.509 DER Ed25519 keys, SHA-256 identities in lowercase hex and canonical HTTPS origins.
 */
internal object ControlPlaneKeyEncoding {
    private val ED25519_DER_PREFIX = byteArrayOf(0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00)
    private const val ED25519_RAW_KEY_LENGTH = 32
    const val SIGNATURE_LENGTH = 64

    /**
     * The servers send canonical *unpadded* base64url. Kotlin's decoder expects padding for the final quantum, while
     * Python's decoder restores it; noncanonical, padded or truncated input is refused.
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun decodeBase64Url(value: String): ByteArray {
        require(
            value.isNotEmpty() && value.length <= 512 && value.all {
                it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_'
            }
        ) { "Invalid base64url encoding" }
        require(value.length % 4 != 1) { "Invalid base64url length" }
        val padded = value + "=".repeat((4 - value.length % 4) % 4)
        val bytes = Base64.UrlSafe.decode(padded)
        require(Base64.UrlSafe.encode(bytes).trimEnd('=') == value) { "Noncanonical base64url" }
        return bytes
    }

    fun rawPublicKey(der: ByteArray): ByteArray {
        require(
            der.size == ED25519_DER_PREFIX.size + ED25519_RAW_KEY_LENGTH &&
                der.copyOfRange(0, ED25519_DER_PREFIX.size).contentEquals(ED25519_DER_PREFIX)
        ) { "Directory/Control Plane key must be X.509 DER Ed25519" }
        return der.copyOfRange(ED25519_DER_PREFIX.size, der.size)
    }

    fun isIdentity(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

    fun isCanonicalHttpsOrigin(value: String): Boolean {
        if (!value.startsWith("https://") || value.length > 253) return false
        val host = value.removePrefix("https://")
        if (host != host.lowercase() || host == "localhost" || host.endsWith(".local") ||
            host.endsWith(".internal") || host.count { it == '.' } < 1 ||
            host.all { it == '.' || it in '0'..'9' }
        ) {
            return false
        }
        return host.split('.').all { label ->
            label.length in 1..63 && label.first().isLetterOrDigit() && label.last().isLetterOrDigit() &&
                label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
        }
    }
}
