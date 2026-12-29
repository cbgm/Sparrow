@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.feature.applock.data.datasource

import com.cbgm.sparrow.feature.applock.data.storage.AppLockSettingsCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLibraryDirectory
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Security.SecItemDelete
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrSynchronizable
import platform.Security.kSecAttrSynchronizableAny
import platform.Security.kSecClass
import platform.Security.kSecClassCertificate
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassIdentity
import platform.Security.kSecClassInternetPassword
import platform.Security.kSecClassKey

/**
 * iOS lets no app clear its own data, so the app removes it itself: every Keychain item of the app, the files in its
 * container and its user defaults. The app cannot end itself; the screen asks the user to close it.
 */
internal class IosAppDataWipeDataSource(
    private val cipher: AppLockSettingsCipher
) : AppDataWipeDataSource {
    override suspend fun wipe() {
        withContext(Dispatchers.Default) {
            cipher.deleteKey()
            val fileManager = NSFileManager.defaultManager
            listOf(NSApplicationSupportDirectory, NSCachesDirectory, NSDocumentDirectory, NSLibraryDirectory).forEach { directory ->
                val url = fileManager.URLsForDirectory(directory, NSUserDomainMask).firstOrNull() as? NSURL
                    ?: error("Could not locate app data directory $directory")
                clearDirectory(fileManager, url)
            }
            clearDirectory(fileManager, NSURL.fileURLWithPath(NSTemporaryDirectory()))
            val bundleIdentifier = requireNotNull(NSBundle.mainBundle.bundleIdentifier) { "Could not determine the bundle identifier" }
            NSUserDefaults.standardUserDefaults.removePersistentDomainForName(bundleIdentifier)
            KEYCHAIN_CLASSES.forEach(::deleteKeychainItems)
        }
    }

    private fun clearDirectory(fileManager: NSFileManager, directory: NSURL) {
        val contents = fileManager.contentsOfDirectoryAtURL(directory, includingPropertiesForKeys = null, options = 0u, error = null)
            ?: return
        contents.mapNotNull { it as? NSURL }.forEach { child ->
            check(fileManager.removeItemAtURL(child, error = null)) { "Could not remove app data at $child" }
        }
    }

    // Without a service or account the query matches every item of this class that belongs to the app.
    private fun deleteKeychainItems(itemClass: CFTypeRef?) {
        val query = requireNotNull(CFDictionaryCreateMutable(null, 0, null, null))
        try {
            CFDictionarySetValue(query, kSecClass, itemClass)
            CFDictionarySetValue(query, kSecAttrSynchronizable, kSecAttrSynchronizableAny)
            val status = SecItemDelete(query)
            check(status == errSecSuccess || status == errSecItemNotFound) { "Could not erase Keychain items ($status)" }
        } finally {
            CFRelease(query)
        }
    }

    private companion object {
        val KEYCHAIN_CLASSES =
            listOf(kSecClassGenericPassword, kSecClassInternetPassword, kSecClassKey, kSecClassCertificate, kSecClassIdentity)
    }
}
