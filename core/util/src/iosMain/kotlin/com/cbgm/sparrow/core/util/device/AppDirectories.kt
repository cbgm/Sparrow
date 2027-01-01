@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.core.util.device

import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.numberWithBool
import kotlin.concurrent.AtomicInt

private val secured = AtomicInt(0)

/**
 * The app's private Application Support folder, created when missing: where Sparrow keeps its database, data store and
 * files on iOS (Android: the app's files directory). Not visible in the Files app.
 *
 * The folder is kept out of iCloud and computer backups: its content is useless without this device's Keychain keys
 * (never backed up either), and Sparrow's data stays on the device. Its files are protected until the first unlock after
 * a restart, like the Keychain keys: the background check for messages can still read them while the phone is locked.
 */
fun applicationSupportPath(): String {
    val directory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null
    )
    val path = requireNotNull(directory?.path) { "The Application Support folder is not available" }
    if (secured.compareAndSet(0, 1)) secure(directory, path)
    return path
}

private fun secure(directory: NSURL, path: String) {
    check(directory.setResourceValue(NSNumber.numberWithBool(true), forKey = NSURLIsExcludedFromBackupKey, error = null)) {
        "Could not keep the app data out of backups"
    }
    NSFileManager.defaultManager.setAttributes(
        mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication),
        ofItemAtPath = path,
        error = null
    )
}
