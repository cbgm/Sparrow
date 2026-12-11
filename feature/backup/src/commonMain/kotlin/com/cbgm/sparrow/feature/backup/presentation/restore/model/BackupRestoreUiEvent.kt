package com.cbgm.sparrow.feature.backup.presentation.restore.model

sealed interface BackupRestoreUiEvent {
    data class PasswordChanged(
        val value: String
    ) : BackupRestoreUiEvent

    data object ConfirmClicked : BackupRestoreUiEvent

    data object DismissClicked : BackupRestoreUiEvent
}
