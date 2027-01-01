package com.cbgm.sparrow.feature.backup.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.backup.device.BackupDocumentLauncher
import com.cbgm.sparrow.feature.backup.device.BackupShareLauncher
import com.cbgm.sparrow.feature.backup.domain.model.backupFileName
import com.cbgm.sparrow.feature.backup.presentation.model.BackupUiEvent
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BackupRoute(
    viewModel: BackupViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fileName = remember(uiState.destinationRequest) { backupFileName(SystemClock.nowEpochMilliseconds()) }

    BackupScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent
    )
    BackupDocumentLauncher(
        requestId = uiState.destinationRequest,
        fileName = fileName,
        onDestination = { destination -> viewModel.onUiEvent(BackupUiEvent.DestinationChosen(destination)) }
    )
    BackupShareLauncher(
        document = uiState.sharedBackup,
        onClosed = { viewModel.onUiEvent(BackupUiEvent.ShareClosed) }
    )
}
