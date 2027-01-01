package com.cbgm.sparrow.feature.share.device

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.media.device.mimeTypeOfFile
import com.cbgm.sparrow.feature.share.domain.model.SharedItem
import com.cbgm.sparrow.feature.share.domain.usecase.ReceiveSharedContentUseCase
import kotlinx.coroutines.launch
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL

/**
 * Takes what another app hands to Sparrow, the iOS counterpart of AndroidShareIntentHandler: a file opened in Sparrow
 * ("Open in Sparrow", Info.plist: CFBundleDocumentTypes) or what was shared through the share extension; ShareHandoff.swift
 * hands both over as copies in the temporary folder. The files are copied right away; "Send to" opens once the copies
 * are ready. ShareHandoff's copies are deleted afterwards.
 */
class IosShareHandler(
    private val receiveSharedContent: ReceiveSharedContentUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    /** False when [text] is blank and none of [addresses] is a file another app handed over. */
    fun handle(text: String, addresses: List<String>): Boolean {
        val files = addresses.mapNotNull { address ->
            val url = NSURL.URLWithString(address) ?: return@mapNotNull null
            val path = url.path ?: return@mapNotNull null
            if (!url.fileURL || path.startsWith(applicationSupportPath())) null else address to path
        }
        if (text.isBlank() && files.isEmpty()) {
            showInDebugBuilds("Share ignored: no usable file in ${addresses.size} addresses")
            return false
        }

        applicationScope.launch {
            receiveSharedContent(text = text, items = files.map { (address, path) -> SharedItem(address, mimeTypeOfFile(path)) })
                .onSuccess { showInDebugBuilds("Share ready: ${files.size} files, opening Send to") }
                .onFailure { error ->
                    SparrowLog.error(TAG, "Nothing that was shared to Sparrow could be added", error)
                    showInDebugBuilds("Share not added: ${(error.cause ?: error).message}")
                }
            files.map { (_, path) -> path }
                .filter { path -> HANDED_OVER_FOLDER in path }
                .forEach { path -> NSFileManager.defaultManager.removeItemAtPath(path, error = null) }
        }
        return true
    }

    /** Sparrow was opened by the share extension, but ShareHandoff.swift found nothing it left: [reason] says why. */
    fun reportNothingReceived(reason: String) {
        SparrowLog.error(TAG, "The share extension's items were not found: $reason")
        showInDebugBuilds("Share not received: $reason")
    }

    // Debug builds show why a share failed on screen, so a test on the iPhone does not need the error log.
    @OptIn(ExperimentalNativeApi::class)
    private fun showInDebugBuilds(message: String) {
        if (Platform.isDebugBinary) SparrowLog.showError(message)
    }

    private companion object {
        const val TAG = "IosShareHandler"

        /** ShareHandoff's folder of copies made only to hand a file over. */
        const val HANDED_OVER_FOLDER = "/sparrow-shared/"
    }
}
