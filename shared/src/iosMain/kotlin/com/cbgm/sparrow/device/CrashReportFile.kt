@file:OptIn(kotlinx.cinterop.BetaInteropApi::class, kotlinx.cinterop.ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package com.cbgm.sparrow.device

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile
import kotlin.concurrent.AtomicInt
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import kotlin.native.ReportUnhandledExceptionHook
import kotlin.native.setUnhandledExceptionHook

private val installed = AtomicInt(0)

// The hook that was there before; it still runs after the file is written (it ends the app).
private var previousHook: ReportUnhandledExceptionHook? = null

/**
 * Debug builds only: an uncaught Kotlin exception is written to `last-crash.txt` in the app's Documents folder before
 * the app ends. iOS's own crash report leaves out the exception's message; this file has it, with the full stack trace,
 * and the Files app shows it under "On My iPhone > Sparrow" (Info.plist: UIFileSharingEnabled).
 */
internal fun installCrashReportFile() {
    if (!Platform.isDebugBinary || !installed.compareAndSet(0, 1)) return
    previousHook = setUnhandledExceptionHook { throwable ->
        runCatching { writeCrashReport(throwable.stackTraceToString()) }
        previousHook?.invoke(throwable)
    }
}

private fun writeCrashReport(text: String) {
    val documents = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String
        ?: return
    NSString.create(string = text).writeToFile("$documents/$CRASH_FILE_NAME", atomically = true, encoding = NSUTF8StringEncoding, error = null)
}

private const val CRASH_FILE_NAME = "last-crash.txt"
