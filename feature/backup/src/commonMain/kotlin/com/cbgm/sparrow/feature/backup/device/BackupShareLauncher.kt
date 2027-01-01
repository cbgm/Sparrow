package com.cbgm.sparrow.feature.backup.device

import androidx.compose.runtime.Composable

/**
 * Opens the system's share sheet for the backup file at [document] (AirDrop, Quick Share, mail or another app) when it
 * is set. [onClosed] follows once the sheet is closed.
 */
@Composable
expect fun BackupShareLauncher(
    document: String?,
    onClosed: () -> Unit
)
