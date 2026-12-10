package com.cbgm.sparrow.feature.backup.presentation.restore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.ui.device.document.OpenDocumentLauncher
import com.cbgm.sparrow.feature.backup.presentation.restore.component.BackupRestorePasswordDialog
import com.cbgm.sparrow.feature.backup.presentation.restore.component.BackupRestoreProgressDialog
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreStageUi
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreUiEvent

/**
 * The restore of a backup on the welcome page: file picker, password and progress. The phone verification in between
 * is shown by the page together with the one for a new identity; [onRestored] follows once the identity is stored.
 */
@Composable
fun BackupRestoreDialogs(
    viewModel: BackupRestoreViewModel,
    onRestored: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.stage) {
        if (state.stage == BackupRestoreStageUi.COMPLETED) onRestored()
        viewModel.finish()
    }

    OpenDocumentLauncher(
        isPicking = state.isPicking,
        onDocument = viewModel::onDocumentPicked
    )
    BackupRestorePasswordDialog(
        state = state,
        onPasswordChange = { viewModel.onUiEvent(BackupRestoreUiEvent.PasswordChanged(it)) },
        onConfirm = { viewModel.onUiEvent(BackupRestoreUiEvent.ConfirmClicked) },
        onDismiss = { viewModel.onUiEvent(BackupRestoreUiEvent.DismissClicked) }
    )
    BackupRestoreProgressDialog(state = state)
}
