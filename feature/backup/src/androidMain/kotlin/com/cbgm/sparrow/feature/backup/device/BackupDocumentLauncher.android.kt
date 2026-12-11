package com.cbgm.sparrow.feature.backup.device

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState

/** Android's file picker: the file survives an uninstall and Sparrow needs no storage permission. */
@Composable
actual fun BackupDocumentLauncher(
    requestId: Int,
    fileName: String,
    onDestination: (String?) -> Unit
) {
    val callback = rememberUpdatedState(onDestination)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_TYPE)) { uri ->
        callback.value(uri?.toString())
    }
    LaunchedEffect(requestId) {
        if (requestId > 0) create.launch(fileName)
    }
}

private const val MIME_TYPE = "application/octet-stream"
