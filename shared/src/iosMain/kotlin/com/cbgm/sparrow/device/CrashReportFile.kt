@file:OptIn(kotlinx.cinterop.BetaInteropApi::class, kotlinx.cinterop.ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package com.cbgm.sparrow.device

import com.cbgm.sparrow.core.util.result.safeCall
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSinceDate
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
        safeCall(logFailure = false) { writeCrashReport(throwable.stackTraceToString()) }
        previousHook?.invoke(throwable)
    }
}

/**
 * Debug builds only: the crash report written since it was last shown, once, for the dialog at the next start
 * (CrashReportAlert.swift); null otherwise.
 */
fun takeNewCrashReport(): String? {
    if (!Platform.isDebugBinary) return null
    val documents = documentsPath() ?: return null
    val manager = NSFileManager.defaultManager
    val reportPath = "$documents/$CRASH_FILE_NAME"
    val shownPath = "$documents/$SHOWN_FILE_NAME"
    val written = manager.attributesOfItemAtPath(reportPath, error = null)?.get(NSFileModificationDate) as? NSDate ?: return null
    val shown = manager.attributesOfItemAtPath(shownPath, error = null)?.get(NSFileModificationDate) as? NSDate
    if (shown != null && shown.timeIntervalSinceDate(written) >= 0.0) return null
    val report = NSString.stringWithContentsOfFile(reportPath, encoding = NSUTF8StringEncoding, error = null) ?: return null
    NSString.create(string = "").writeToFile(shownPath, atomically = true, encoding = NSUTF8StringEncoding, error = null)
    return report
}

private fun writeCrashReport(text: String) {
    val documents = documentsPath() ?: return
    NSString.create(string = text).writeToFile("$documents/$CRASH_FILE_NAME", atomically = true, encoding = NSUTF8StringEncoding, error = null)
}

private fun documentsPath(): String? =
    NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String

private const val CRASH_FILE_NAME = "last-crash.txt"

// Its date says when the dialog last showed the report.
private const val SHOWN_FILE_NAME = ".last-crash-shown"
