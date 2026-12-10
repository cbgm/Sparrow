package com.cbgm.sparrow.core.ui.device.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** Not available on iOS yet: the picker reports that nothing was picked. */
@Composable
actual fun OpenDocumentLauncher(
    isPicking: Boolean,
    onDocument: (String?) -> Unit
) {
    LaunchedEffect(isPicking) {
        if (isPicking) onDocument(null)
    }
}
