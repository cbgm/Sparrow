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
 * Takes a file another app opens in Sparrow ("Open in Sparrow", Info.plist: CFBundleDocumentTypes), the iOS
 * counterpart of AndroidShareIntentHandler. The file is copied right away; "Send to" opens once the copy is ready.
 * A copy iOS put into Sparrow's Documents/Inbox for it is deleted afterwards, so it does not stay in the Files app.
 */
class IosShareHandler(
    private val receiveSharedContent: ReceiveSharedContentUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    fun handle(address: String): Boolean {
        val url = NSURL.URLWithString(address) ?: return false
        val path = url.path ?: return false
        if (!url.fileURL || path.startsWith(applicationSupportPath())) return false

        applicationScope.launch {
            receiveSharedContent(text = "", items = listOf(SharedItem(address, mimeTypeOfFile(path))))
                .onFailure { error -> SparrowLog.error(TAG, "Nothing that was opened in Sparrow could be added", error) }
            if (INBOX_FOLDER in path) NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        }
        return true
    }

    private companion object {
        const val TAG = "IosShareHandler"
        const val INBOX_FOLDER = "/Documents/Inbox/"
    }
}
