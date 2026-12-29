@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.data.database.security

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.kCCHmacAlgSHA256

/** HMAC-SHA256 of [message] under [key], both not empty, from the system's CommonCrypto. */
internal fun hmacSha256(key: ByteArray, message: ByteArray): ByteArray {
    require(key.isNotEmpty() && message.isNotEmpty()) { "HMAC key and message must not be empty" }
    val mac = ByteArray(CC_SHA256_DIGEST_LENGTH)
    key.usePinned { pinnedKey ->
        message.usePinned { pinnedMessage ->
            mac.usePinned { pinnedMac ->
                CCHmac(
                    kCCHmacAlgSHA256,
                    pinnedKey.addressOf(0),
                    key.size.toULong(),
                    pinnedMessage.addressOf(0),
                    message.size.toULong(),
                    pinnedMac.addressOf(0)
                )
            }
        }
    }
    return mac
}
