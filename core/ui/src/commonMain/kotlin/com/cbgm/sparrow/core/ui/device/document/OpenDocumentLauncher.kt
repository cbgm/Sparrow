package com.cbgm.sparrow.core.ui.device.document

import androidx.compose.runtime.Composable

/**
 * Opens the system's file picker when [isPicking] turns true. [onDocument] gets the picked document's address, or
 * null when the user backed out. Reaches files anywhere, also in cloud storage, without a storage permission.
 */
@Composable
expect fun OpenDocumentLauncher(
    isPicking: Boolean,
    onDocument: (String?) -> Unit
)
