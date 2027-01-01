@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, ExperimentalUnsignedTypes::class)

package com.cbgm.sparrow.feature.applock.device

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.extensions.hexToByteArray
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
import com.ionspin.kotlin.crypto.aead.AuthenticatedEncryptionWithAssociatedData
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanFalse
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.Foundation.NSUserDefaults
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleWhenUnlockedThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecAttrSynchronizable
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/** XChaCha20-Poly1305 with a random key kept in the device-only Keychain. */
internal class IosAppLockSettingsCipherDataSource : AppLockSettingsCipherDataSource {
    private val mutex = Mutex()

    override suspend fun encrypt(plaintext: String, associatedData: String): String =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                SodiumRuntime.initialize().getOrThrow()
                ensureInstallMarker()
                val key = getOrCreateKey()
                val nonce = LibsodiumRandom.buf(NONCE_SIZE)
                val message = plaintext.encodeToByteArray()
                val aad = associatedData.encodeToByteArray()
                val sodiumMessage = message.toUByteArray()
                val sodiumAad = aad.toUByteArray()
                val sodiumKey = key.toUByteArray()
                try {
                    val ciphertext = AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfEncrypt(
                        message = sodiumMessage,
                        associatedData = sodiumAad,
                        nonce = nonce,
                        key = sodiumKey
                    )
                    try {
                        (nonce.toByteArray() + ciphertext.toByteArray()).toHexString()
                    } finally {
                        ciphertext.fill(0U)
                    }
                } finally {
                    message.fill(0)
                    aad.fill(0)
                    sodiumMessage.fill(0U)
                    sodiumAad.fill(0U)
                    key.fill(0)
                    nonce.fill(0U)
                    sodiumKey.fill(0U)
                }
            }
        }

    override suspend fun decrypt(ciphertext: String, associatedData: String): String =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                SodiumRuntime.initialize().getOrThrow()
                ensureInstallMarker()
                val encryptedBytes = ciphertext.hexToByteArray()
                require(encryptedBytes.size > NONCE_SIZE + TAG_SIZE) {
                    "Stored App Lock ciphertext is invalid"
                }
                val key = requireNotNull(readKey()) { "App Lock Keychain key is missing" }
                val nonce = encryptedBytes.copyOfRange(0, NONCE_SIZE).toUByteArray()
                val ciphertextBytes = encryptedBytes.copyOfRange(NONCE_SIZE, encryptedBytes.size).toUByteArray()
                val aad = associatedData.encodeToByteArray()
                val sodiumAad = aad.toUByteArray()
                val sodiumKey = key.toUByteArray()
                try {
                    val sodiumPlaintext = AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfDecrypt(
                        ciphertextAndTag = ciphertextBytes,
                        associatedData = sodiumAad,
                        nonce = nonce,
                        key = sodiumKey
                    )
                    val plaintext = sodiumPlaintext.toByteArray()
                    try {
                        plaintext.decodeToString()
                    } finally {
                        plaintext.fill(0)
                        sodiumPlaintext.fill(0U)
                    }
                } finally {
                    encryptedBytes.fill(0)
                    ciphertextBytes.fill(0U)
                    aad.fill(0)
                    sodiumAad.fill(0U)
                    key.fill(0)
                    nonce.fill(0U)
                    sodiumKey.fill(0U)
                }
            }
        }

    override suspend fun hasKey(): Boolean =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                ensureInstallMarker()
                readKey()?.let { key ->
                    key.fill(0)
                    true
                } ?: false
            }
        }

    override suspend fun deleteKey() {
        withContext(Dispatchers.Default) {
            mutex.withLock {
                removeKeyItem()
            }
        }
    }

    private fun ensureInstallMarker() {
        val defaults = NSUserDefaults.standardUserDefaults
        if (defaults.boolForKey(INSTALL_MARKER)) return

        readKey()?.fill(0)
        removeKeyItem()
        defaults.setBool(true, INSTALL_MARKER)
    }

    private fun removeKeyItem() {
        withQuery { query ->
            val status = SecItemDelete(query)
            check(status == errSecSuccess || status == errSecItemNotFound) {
                "Could not delete App Lock Keychain key ($status)"
            }
        }
    }

    private fun getOrCreateKey(): ByteArray {
        readKey()?.let { return it }
        val sodiumKey = LibsodiumRandom.buf(KEY_SIZE)
        val generatedKey = sodiumKey.toByteArray()
        sodiumKey.fill(0U)
        return try {
            storeKey(generatedKey)
            generatedKey
        } catch (error: Throwable) {
            generatedKey.fill(0)
            throw error
        }
    }

    private fun readKey(): ByteArray? =
        withQuery { query ->
            CFDictionarySetValue(query, kSecReturnData, kCFBooleanTrue)
            CFDictionarySetValue(query, kSecMatchLimit, kSecMatchLimitOne)
            memScoped {
                val result = alloc<CFTypeRefVar>()
                when (val status = SecItemCopyMatching(query, result.ptr)) {
                    errSecItemNotFound -> null
                    errSecSuccess -> {
                        val data = requireNotNull(result.value) as CFDataRef
                        try {
                            val bytes = requireNotNull(CFDataGetBytePtr(data)).readBytes(
                                CFDataGetLength(data).toInt()
                            )
                            require(bytes.size == KEY_SIZE) { "App Lock Keychain key has an invalid length" }
                            bytes
                        } finally {
                            CFRelease(data)
                        }
                    }
                    else -> error("Could not read App Lock Keychain key ($status)")
                }
            }
        }

    private fun storeKey(key: ByteArray) {
        key.usePinned { pinned ->
            val data = requireNotNull(CFDataCreate(null, pinned.addressOf(0).reinterpret(), key.size.toLong()))
            try {
                withQuery { query ->
                    CFDictionarySetValue(query, kSecValueData, data)
                    CFDictionarySetValue(query, kSecAttrAccessible, kSecAttrAccessibleWhenUnlockedThisDeviceOnly)
                    check(SecItemAdd(query, null) == errSecSuccess) {
                        "Could not save App Lock Keychain key"
                    }
                }
            } finally {
                CFRelease(data)
            }
        }
    }

    private fun <T> withQuery(block: (CFMutableDictionaryRef) -> T): T {
        val query = requireNotNull(CFDictionaryCreateMutable(null, 0, null, null))
        val service = requireNotNull(
            CFStringCreateWithCString(null, KEYCHAIN_SERVICE, kCFStringEncodingUTF8)
        )
        val account = requireNotNull(
            CFStringCreateWithCString(null, KEYCHAIN_ACCOUNT, kCFStringEncodingUTF8)
        )
        try {
            CFDictionarySetValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(query, kSecAttrService, service)
            CFDictionarySetValue(query, kSecAttrAccount, account)
            CFDictionarySetValue(query, kSecAttrSynchronizable, kCFBooleanFalse)
            return block(query)
        } finally {
            CFRelease(query)
            CFRelease(service)
            CFRelease(account)
        }
    }

    private fun ByteArray.toUByteArray(): UByteArray = UByteArray(size) { index -> this[index].toUByte() }

    private fun UByteArray.toByteArray(): ByteArray = ByteArray(size) { index -> this[index].toByte() }

    private companion object {
        const val KEYCHAIN_SERVICE = "com.cbgm.sparrow.applock.settings.v1"
        const val KEYCHAIN_ACCOUNT = "settings-encryption-key"
        const val INSTALL_MARKER = "com.cbgm.sparrow.applock.settings.initialized"
        const val KEY_SIZE = 32
        const val NONCE_SIZE = 24
        const val TAG_SIZE = 16
    }
}
