package com.cbgm.sparrow.feature.backup.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** Backups are not available on iOS yet: the picker reports that nothing was picked. */
@Composable
actual fun BackupDocumentLauncher(
    requestId: Int,
    fileName: String,
    onDestination: (String?) -> Unit
) {
    LaunchedEffect(requestId) {
        if (requestId > 0) onDestination(null)
    }
}
