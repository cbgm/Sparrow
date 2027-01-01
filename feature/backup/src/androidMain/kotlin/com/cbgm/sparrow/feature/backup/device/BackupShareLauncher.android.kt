package com.cbgm.sparrow.feature.backup.device

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.cbgm.sparrow.core.ui.device.shareChooser
import java.io.File

/** Android's share sheet; the picked app reads the file through BackupFileProvider. */
@Composable
actual fun BackupShareLauncher(
    document: String?,
    onClosed: () -> Unit
) {
    val context = LocalContext.current
    val callback = rememberUpdatedState(onClosed)
    val share = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { callback.value() }
    LaunchedEffect(document) {
        val path = document?.toUri()?.path ?: return@LaunchedEffect
        val uri = FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", File(path))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        share.launch(context.shareChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

/** Also in AndroidManifest.xml. */
private const val AUTHORITY_SUFFIX = ".backup.files"
private const val MIME_TYPE = "application/octet-stream"
