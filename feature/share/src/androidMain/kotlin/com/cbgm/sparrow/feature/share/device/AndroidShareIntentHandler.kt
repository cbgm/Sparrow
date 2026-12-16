package com.cbgm.sparrow.feature.share.device

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.share.domain.model.SharedItem
import com.cbgm.sparrow.feature.share.domain.usecase.ReceiveSharedContentUseCase
import kotlinx.coroutines.launch
import com.cbgm.sparrow.resources.R as ResourcesR

/**
 * Takes what another app shares to Sparrow (send and send multiple). The items are copied right away, while the
 * sharing app's read grant is valid; "Send to" opens once the copies are ready.
 */
class AndroidShareIntentHandler(
    private val context: Context,
    private val receiveSharedContent: ReceiveSharedContentUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    fun handle(intent: Intent?): Boolean {
        if (intent == null || (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE)) return false

        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        val items = sharedUris(intent).filter(::isForeignContent).map { uri -> SharedItem(uri.toString(), mimeType(uri, intent)) }
        applicationScope.launch {
            receiveSharedContent(text, items).onFailure { error ->
                SparrowLog.error(TAG, context.getString(ResourcesR.string.share_nothing_added), error)
            }
        }
        return true
    }

    private fun sharedUris(intent: Intent): List<Uri> {
        val extras =
            if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            } else {
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            }
        val clips = intent.clipData?.let { clip -> (0 until clip.itemCount).mapNotNull { index -> clip.getItemAt(index).uri } }
        return (extras + clips.orEmpty()).distinctBy(Uri::toString)
    }

    // Only content another app grants: never a plain file path and never Sparrow's own files.
    private fun isForeignContent(uri: Uri): Boolean =
        uri.scheme == ContentResolver.SCHEME_CONTENT &&
            uri.authority?.startsWith(context.packageName) == false

    private fun mimeType(
        uri: Uri,
        intent: Intent
    ): String =
        context.contentResolver.getType(uri)
            ?: intent.type?.takeUnless { type -> type.endsWith("/*") }
            ?: "application/octet-stream"

    private companion object {
        const val TAG = "AndroidShareIntentHandler"
    }
}
