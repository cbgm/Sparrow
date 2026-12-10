package com.cbgm.sparrow.core.ui.device.document

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState

@Composable
actual fun OpenDocumentLauncher(
    isPicking: Boolean,
    onDocument: (String?) -> Unit
) {
    val callback = rememberUpdatedState(onDocument)
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        callback.value(uri?.toString())
    }
    LaunchedEffect(isPicking) {
        if (isPicking) open.launch(arrayOf(ANY_FILE))
    }
}

// Sparrow's files keep their own extensions, which Android does not know a type for.
private const val ANY_FILE = "*/*"
