@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.feature.applock.device

import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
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
import kotlin.system.exitProcess

/**
 * iOS lets no app clear its own data, so the app removes it itself: every Keychain item of the app first (the database
 * and file keys are among them, so everything encrypted is unreadable from then on, like Android erasing the database
 * key first), then the files in its container and its user defaults. A file iOS keeps for itself (Documents/Inbox,
 * Library/SplashBoard) cannot be removed and is skipped instead of stopping the wipe. Then the app ends, like Android
 * ends it after clearing the data: nothing is left on screen that tells of the wipe, and the next start is a new one.
 */
internal class IosAppDataWipeDataSource(
    private val appLockSettingsCipherDataSource: AppLockSettingsCipherDataSource
) : AppDataWipeDataSource {
    override suspend fun wipe() {
        withContext(Dispatchers.Default) {
            appLockSettingsCipherDataSource.deleteKey()
            // The keys first: Sparrow's keys are all generic passwords, which must go; the other classes are best effort.
            val keychainStatus = KEYCHAIN_CLASSES.associateWith(::deleteKeychainItems)
            val keysStatus = keychainStatus.getValue(kSecClassGenericPassword)
            check(keysStatus == errSecSuccess || keysStatus == errSecItemNotFound) {
                "Could not erase Keychain items ($keysStatus)"
            }
            val fileManager = NSFileManager.defaultManager
            listOf(NSApplicationSupportDirectory, NSCachesDirectory, NSDocumentDirectory, NSLibraryDirectory).forEach { directory ->
                (fileManager.URLsForDirectory(directory, NSUserDomainMask).firstOrNull() as? NSURL)
                    ?.let { url -> clearDirectory(fileManager, url) }
            }
            clearDirectory(fileManager, NSURL.fileURLWithPath(NSTemporaryDirectory()))
            NSBundle.mainBundle.bundleIdentifier?.let(NSUserDefaults.standardUserDefaults::removePersistentDomainForName)
        }
        exitProcess(0)
    }

    private fun clearDirectory(fileManager: NSFileManager, directory: NSURL) {
        val contents = fileManager.contentsOfDirectoryAtURL(directory, includingPropertiesForKeys = null, options = 0u, error = null)
            ?: return
        contents.filterIsInstance<NSURL>().forEach { child ->
            if (!fileManager.removeItemAtURL(child, error = null)) {
                // A folder iOS keeps for itself: remove what is inside it instead.
                clearDirectory(fileManager, child)
            }
        }
    }

    // Without a service or account the query matches every item of this class that belongs to the app.
    private fun deleteKeychainItems(itemClass: CFTypeRef?): Int {
        val query = requireNotNull(CFDictionaryCreateMutable(null, 0, null, null))
        return try {
            CFDictionarySetValue(query, kSecClass, itemClass)
            CFDictionarySetValue(query, kSecAttrSynchronizable, kSecAttrSynchronizableAny)
            SecItemDelete(query)
        } finally {
            CFRelease(query)
        }
    }

    private companion object {
        val KEYCHAIN_CLASSES =
            listOf(kSecClassGenericPassword, kSecClassInternetPassword, kSecClassKey, kSecClassCertificate, kSecClassIdentity)
    }
}
