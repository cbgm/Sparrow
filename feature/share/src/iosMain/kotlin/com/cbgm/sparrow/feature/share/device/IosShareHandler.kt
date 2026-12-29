package com.cbgm.sparrow.feature.share.device

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.media.device.mimeTypeOfFile
import com.cbgm.sparrow.feature.share.domain.model.SharedItem
import com.cbgm.sparrow.feature.share.domain.usecase.ReceiveSharedContentUseCase
import kotlinx.coroutines.launch
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL

/**
 * Takes what another app hands to Sparrow, the iOS counterpart of AndroidShareIntentHandler: a file opened in Sparrow
 * ("Open in Sparrow", Info.plist: CFBundleDocumentTypes) or what was shared through the share extension
 * (ShareHandoff.swift). The files are copied right away; "Send to" opens once the copies are ready. The copies iOS put
 * into Documents/Inbox and the ones ShareHandoff wrote to the temporary folder are deleted afterwards.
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
        if (text.isBlank() && files.isEmpty()) return false

        applicationScope.launch {
            receiveSharedContent(text = text, items = files.map { (address, path) -> SharedItem(address, mimeTypeOfFile(path)) })
                .onFailure { error -> SparrowLog.error(TAG, "Nothing that was shared to Sparrow could be added", error) }
            files.map { (_, path) -> path }
                .filter { path -> HANDED_OVER_FOLDERS.any { folder -> folder in path } }
                .forEach { path -> NSFileManager.defaultManager.removeItemAtPath(path, error = null) }
        }
        return true
    }

    private companion object {
        const val TAG = "IosShareHandler"

        /** Copies made only to hand a file over: iOS's Inbox for "Open in" and ShareHandoff's folder. */
        val HANDED_OVER_FOLDERS = listOf("/Documents/Inbox/", "/sparrow-shared/")
    }
}
