@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.core.util.device

import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/**
 * The app's private Application Support folder, created when missing: where Sparrow keeps its files on iOS (Android:
 * the app's files directory). Not visible in the Files app.
 */
fun applicationSupportPath(): String {
    val directory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null
    )
    return requireNotNull(directory?.path) { "The Application Support folder is not available" }
}
