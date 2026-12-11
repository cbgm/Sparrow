package com.cbgm.sparrow.feature.backup.device

import androidx.compose.runtime.Composable

/**
 * Opens the system's "save as" picker each time [requestId] grows. [onDestination] gets the picked document's address,
 * or null when the user backed out.
 */
@Composable
expect fun BackupDocumentLauncher(
    requestId: Int,
    fileName: String,
    onDestination: (String?) -> Unit
)
