@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.core.util.security

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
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
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecAttrSynchronizable
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * One secret in the iOS Keychain: this device only (never in iCloud or a device backup), readable after the first
 * unlock since boot, so background work can use it too.
 *
 * Keychain items survive uninstalling the app, unlike its files. [read] therefore deletes an item left from an earlier
 * installation before it reads, the way the Android key files are gone after an uninstall.
 */
class KeychainItem(
    private val service: String,
    private val account: String
) {
    /** The stored bytes, or null when there are none. */
    fun read(): ByteArray? {
        forgetEarlierInstallation()
        return withQuery { query ->
            CFDictionarySetValue(query, kSecReturnData, kCFBooleanTrue)
            CFDictionarySetValue(query, kSecMatchLimit, kSecMatchLimitOne)
            memScoped {
                val result = alloc<CFTypeRefVar>()
                when (val status = SecItemCopyMatching(query, result.ptr)) {
                    errSecItemNotFound -> null
                    errSecSuccess -> {
                        val data = requireNotNull(result.value) as CFDataRef
                        try {
                            val length = CFDataGetLength(data).toInt()
                            if (length == 0) ByteArray(0) else requireNotNull(CFDataGetBytePtr(data)).readBytes(length)
                        } finally {
                            CFRelease(data)
                        }
                    }
                    else -> error("Could not read the Keychain item $service ($status)")
                }
            }
        }
    }

    /** Stores [value] in place of what was there, in one step. */
    fun write(value: ByteArray) {
        forgetEarlierInstallation()
        require(value.isNotEmpty()) { "A Keychain item needs content" }
        value.usePinned { pinned ->
            val data = requireNotNull(CFDataCreate(null, pinned.addressOf(0).reinterpret(), value.size.toLong()))
            try {
                val updated = withQuery { query ->
                    val changes = requireNotNull(CFDictionaryCreateMutable(null, 0, null, null))
                    try {
                        CFDictionarySetValue(changes, kSecValueData, data)
                        SecItemUpdate(query, changes)
                    } finally {
                        CFRelease(changes)
                    }
                }
                when (updated) {
                    errSecSuccess -> Unit
                    errSecItemNotFound -> withQuery { query ->
                        CFDictionarySetValue(query, kSecValueData, data)
                        CFDictionarySetValue(query, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
                        val added = SecItemAdd(query, null)
                        check(added == errSecSuccess) { "Could not save the Keychain item $service ($added)" }
                    }
                    else -> error("Could not save the Keychain item $service ($updated)")
                }
            } finally {
                CFRelease(data)
            }
        }
    }

    fun delete() {
        withQuery { query ->
            val status = SecItemDelete(query)
            check(status == errSecSuccess || status == errSecItemNotFound) {
                "Could not delete the Keychain item $service ($status)"
            }
        }
    }

    private fun forgetEarlierInstallation() {
        val defaults = NSUserDefaults.standardUserDefaults
        val marker = "$service.installed"
        if (defaults.boolForKey(marker)) return
        delete()
        defaults.setBool(true, marker)
    }

    private fun <T> withQuery(block: (CFMutableDictionaryRef) -> T): T {
        val query = requireNotNull(CFDictionaryCreateMutable(null, 0, null, null))
        val serviceName = requireNotNull(CFStringCreateWithCString(null, service, kCFStringEncodingUTF8))
        val accountName = requireNotNull(CFStringCreateWithCString(null, account, kCFStringEncodingUTF8))
        try {
            CFDictionarySetValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(query, kSecAttrService, serviceName)
            CFDictionarySetValue(query, kSecAttrAccount, accountName)
            CFDictionarySetValue(query, kSecAttrSynchronizable, kCFBooleanFalse)
            return block(query)
        } finally {
            CFRelease(query)
            CFRelease(serviceName)
            CFRelease(accountName)
        }
    }
}
